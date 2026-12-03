package com.meuapp.printstudio

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper

// Acha a impressora no Wi-Fi e conversa com ela.
class Rede(private val a: MainActivity) {

    private val handler = Handler(Looper.getMainLooper())
    private var nsd: NsdManager? = null
    private var descoberta: NsdManager.DiscoveryListener? = null
    private var achou = false
    private var mostrando = false
    private val recusados = HashSet<String>()

    fun conectar(ip: String) {
        val s = a.sessao
        if (!Seguranca.ipDaRedeLocal(ip)) {
            s.conectada = false
            s.mensagem = "Esse número (IP) não é da rede da sua casa. " +
                "Use um número que comece com 192.168, 10. ou 172.16 a 172.31."
            a.atualizarSeAtualizavel()
            return
        }
        s.ip = ip
        s.conectada = false
        s.mensagem = "Conectando..."
        a.atualizarSeAtualizavel()
        Thread {
            try {
                val r = IppCliente.obterAtributos(ip, s.porta, s.caminho)
                a.runOnUiThread { aplicar(ip, r) }
            } catch (e: CertificadoMudouException) {
                a.runOnUiThread {
                    s.conectada = false
                    s.mensagem = "O certificado da impressora mudou. Se você atualizou ou trocou " +
                        "a impressora, vá em Configurações, toque em Esquecer impressora e conecte " +
                        "de novo. Se não, não use esta rede."
                    a.atualizarSeAtualizavel()
                }
            } catch (e: Exception) {
                a.runOnUiThread {
                    s.mensagem =
                        "Não consegui falar com a impressora. Confira o Wi-Fi e o número (IP)."
                    a.atualizarSeAtualizavel()
                }
            }
        }.start()
    }

    private fun aplicar(ip: String, r: IppResposta) {
        val s = a.sessao
        if (!r.deuCerto) {
            s.conectada = false
            s.mensagem = "A impressora respondeu com erro (código ${r.status})."
            a.atualizarSeAtualizavel()
            return
        }
        s.conectada = true
        s.protegida = Protecao.protegida(ip, s.porta)
        s.ip = ip
        a.getSharedPreferences("print_studio", Context.MODE_PRIVATE).edit()
            .putString("ip", ip)
            .putInt("porta", s.porta)
            .putString("caminho", s.caminho)
            .apply()

        s.nomeImpressora = r.texto("printer-make-and-model") ?: r.texto("printer-name") ?: "Impressora"
        s.situacao = when (r.numeros("printer-state").firstOrNull()) {
            3 -> "pronta"
            4 -> "imprimindo"
            5 -> "parada"
            else -> "conectada"
        }

        val nomes = r.textos("marker-names")
        val niveis = r.numeros("marker-levels")
        val cores = r.textos("marker-colors")
        val lista = ArrayList<Tinta>()
        for (i in niveis.indices) {
            if (niveis[i] < 0 || niveis[i] > 100) continue
            val nome = nomeAmigavel(if (i < nomes.size) nomes[i] else "tinta ${i + 1}")
            val cor = if (i < cores.size) corDe(cores[i]) else Color.GRAY
            lista.add(Tinta(nome, niveis[i], cor))
        }
        s.tintas = lista

        val chaves = r.textos("media-type-supported")
        if (chaves.isNotEmpty()) {
            val tipos = ArrayList<Tipo>()
            tipos.add(Tipo("Automático (a impressora decide)", null))
            for (c in chaves) {
                tipos.add(Tipo(Catalogo.nomeDoTipo(c), c))
            }
            s.tipos = tipos
        }

        s.mensagem = "Conectada."
        a.atualizarSeAtualizavel()
    }

    private fun nomeAmigavel(bruto: String): String {
        val b = bruto.lowercase()
        return when {
            b.contains("black") -> "Preto"
            b.contains("cyan") -> "Ciano"
            b.contains("magenta") -> "Magenta"
            b.contains("yellow") -> "Amarelo"
            else -> bruto
        }
    }

    private fun corDe(t: String): Int {
        return try {
            Color.parseColor(t)
        } catch (e: Exception) {
            Color.GRAY
        }
    }

    // ---------- Achar a impressora ----------

    fun procurar() {
        pararBusca()
        achou = false
        mostrando = false
        recusados.clear()
        val s = a.sessao
        s.mensagem = "Procurando a impressora no Wi-Fi..."
        a.atualizarSeAtualizavel()

        val gerente = a.getSystemService(Context.NSD_SERVICE) as NsdManager
        nsd = gerente
        val ouvinte = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(tipo: String) {}

            override fun onServiceFound(servico: NsdServiceInfo) {
                try {
                    gerente.resolveService(servico, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo, erro: Int) {}
                        override fun onServiceResolved(info: NsdServiceInfo) {
                            encontrou(info)
                        }
                    })
                } catch (e: Exception) {
                    // outra resolução em andamento; tudo bem
                }
            }

            override fun onServiceLost(servico: NsdServiceInfo) {}
            override fun onDiscoveryStopped(tipo: String) {}

            override fun onStartDiscoveryFailed(tipo: String, erro: Int) {
                a.runOnUiThread {
                    s.mensagem = "Não consegui procurar. Digite o número (IP) da impressora."
                    a.atualizarSeAtualizavel()
                }
            }

            override fun onStopDiscoveryFailed(tipo: String, erro: Int) {}
        }
        descoberta = ouvinte
        try {
            gerente.discoverServices("_ipp._tcp", NsdManager.PROTOCOL_DNS_SD, ouvinte)
        } catch (e: Exception) {
            s.mensagem = "Não consegui procurar. Digite o número (IP) da impressora."
            a.atualizarSeAtualizavel()
            return
        }
        handler.postDelayed({
            if (descoberta === ouvinte) {
                pararBusca()
                if (!achou) {
                    s.mensagem =
                        "Não achei. Confira se o celular e a impressora estão no mesmo Wi-Fi."
                    a.atualizarSeAtualizavel()
                }
            }
        }, 12000)
    }

    private fun encontrou(info: NsdServiceInfo) {
        val endereco = info.host?.hostAddress ?: return
        // Só aceita impressora com IP da rede de casa.
        if (!Seguranca.ipDaRedeLocal(endereco)) return
        val rp = info.attributes["rp"]?.toString(Charsets.UTF_8)
        val rpLimpo = rp?.trimStart('/') ?: ""
        val porta = if (Seguranca.portaValida(info.port)) info.port else 631
        val caminho = if (Seguranca.caminhoValido(rpLimpo)) rpLimpo else "ipp/print"
        val nome = info.serviceName ?: "Impressora"
        a.runOnUiThread {
            if (mostrando || recusados.contains(endereco) || descoberta == null) return@runOnUiThread
            mostrando = true
            achou = true
            perguntar(nome, endereco, porta, caminho)
        }
    }

    // Antes de usar a impressora achada, pergunta se ela é mesmo a sua.
    private fun perguntar(nome: String, ip: String, porta: Int, caminho: String) {
        if (a.isFinishing || a.isDestroyed) {
            mostrando = false
            return
        }
        AlertDialog.Builder(a)
            .setTitle("Achei uma impressora")
            .setMessage("Nome: $nome\nNúmero (IP): $ip\n\nÉ a sua impressora?")
            .setCancelable(false)
            .setPositiveButton("Sim, usar") { _, _ ->
                mostrando = false
                val s = a.sessao
                s.porta = porta
                s.caminho = caminho
                pararBusca()
                conectar(ip)
            }
            .setNegativeButton("Não") { _, _ ->
                mostrando = false
                recusados.add(ip)
                a.sessao.mensagem = if (descoberta != null) {
                    "Tudo bem. Continuo procurando..."
                } else {
                    "Tudo bem. Toque em Procurar para tentar de novo, ou digite o IP."
                }
                a.atualizarSeAtualizavel()
            }
            .show()
    }

    fun pararBusca() {
        val ouvinte = descoberta
        val gerente = nsd
        descoberta = null
        if (ouvinte != null && gerente != null) {
            try {
                gerente.stopServiceDiscovery(ouvinte)
            } catch (e: Exception) {
                // já estava parada
            }
        }
    }
}
