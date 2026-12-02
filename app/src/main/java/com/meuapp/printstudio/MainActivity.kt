package com.meuapp.printstudio

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.pm.PackageInfoCompat
import com.google.android.material.switchmaterial.SwitchMaterial
import java.io.ByteArrayOutputStream

private class Papel(val nome: String, val media: String, val largura: Int, val altura: Int) {
    override fun toString() = nome
}

private class Tipo(val nome: String, val chave: String?) {
    override fun toString() = nome
}

private class Qualidade(val nome: String, val valor: Int) {
    override fun toString() = nome
}

class MainActivity : AppCompatActivity() {

    private val papeis = listOf(
        Papel("10x15 cm (foto)", "na_index-4x6_4x6in", 10160, 15240),
        Papel("13x18 cm (foto)", "na_5x7_5x7in", 12700, 17780),
        Papel("A6", "iso_a6_105x148mm", 10500, 14800),
        Papel("A5", "iso_a5_148x210mm", 14800, 21000),
        Papel("A4", "iso_a4_210x297mm", 21000, 29700),
        Papel("Carta", "na_letter_8.5x11in", 21590, 27940)
    )

    private val nomesDeTipo = mapOf(
        "stationery" to "Papel comum",
        "stationery-inkjet" to "Papel comum (jato de tinta)",
        "stationery-coated" to "Papel revestido",
        "stationery-heavyweight" to "Papel grosso",
        "photographic" to "Papel foto",
        "photographic-glossy" to "Foto brilhante",
        "photographic-matte" to "Foto fosco",
        "photographic-semi-gloss" to "Foto semibrilho",
        "cardstock" to "Cartão",
        "envelope" to "Envelope",
        "labels" to "Etiqueta",
        "transparency" to "Transparência",
        "auto" to "Automático"
    )

    private val tiposPadrao = listOf(
        Tipo("Automático (a impressora decide)", null),
        Tipo("Papel comum", "stationery"),
        Tipo("Foto brilhante", "photographic-glossy"),
        Tipo("Foto fosco", "photographic-matte")
    )

    private val qualidades = listOf(
        Qualidade("Rascunho", 3),
        Qualidade("Normal", 4),
        Qualidade("Alta", 5)
    )

    private val handler = Handler(Looper.getMainLooper())

    private var foto: Bitmap? = null
    private var conectada = false
    private var porta = 631
    private var caminho = "ipp/print"

    private var nsd: NsdManager? = null
    private var descoberta: NsdManager.DiscoveryListener? = null
    private var achouAlgo = false

    private lateinit var campoIp: EditText
    private lateinit var textoEstado: TextView
    private lateinit var textoInfo: TextView
    private lateinit var textoResultado: TextView
    private lateinit var spPapel: Spinner
    private lateinit var spTipo: Spinner
    private lateinit var spQualidade: Spinner
    private lateinit var spCor: Spinner
    private lateinit var chaveSemBorda: SwitchMaterial
    private lateinit var campoCopias: EditText
    private lateinit var botaoImprimir: Button

    private val escolherFoto =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) abrirFoto(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        campoIp = findViewById(R.id.campo_ip)
        textoEstado = findViewById(R.id.texto_estado)
        textoInfo = findViewById(R.id.texto_info)
        textoResultado = findViewById(R.id.texto_resultado)
        spPapel = findViewById(R.id.spinner_papel)
        spTipo = findViewById(R.id.spinner_tipo)
        spQualidade = findViewById(R.id.spinner_qualidade)
        spCor = findViewById(R.id.spinner_cor)
        chaveSemBorda = findViewById(R.id.chave_sem_borda)
        campoCopias = findViewById(R.id.campo_copias)
        botaoImprimir = findViewById(R.id.botao_imprimir)

        spPapel.adapter = adaptador(papeis)
        spTipo.adapter = adaptador(tiposPadrao)
        spQualidade.adapter = adaptador(qualidades)
        spQualidade.setSelection(2)
        spCor.adapter = adaptador(listOf("Colorido", "Preto e branco"))

        val guardado = getSharedPreferences("print_studio", Context.MODE_PRIVATE)
            .getString("ip", "") ?: ""
        campoIp.setText(guardado)

        findViewById<Button>(R.id.botao_procurar).setOnClickListener { procurar() }
        findViewById<Button>(R.id.botao_conectar).setOnClickListener { conectar() }
        findViewById<Button>(R.id.botao_escolher).setOnClickListener {
            escolherFoto.launch("image/*")
        }
        botaoImprimir.setOnClickListener { imprimir() }

        if (guardado.isNotEmpty()) conectar()
        verificarAtualizacao()
    }

    override fun onDestroy() {
        pararBusca()
        super.onDestroy()
    }

    private fun <T> adaptador(lista: List<T>): ArrayAdapter<T> {
        val a = ArrayAdapter(this, android.R.layout.simple_spinner_item, lista)
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        return a
    }

    // ---------- Atualização do app ----------

    private fun verificarAtualizacao() {
        val atual = try {
            PackageInfoCompat.getLongVersionCode(packageManager.getPackageInfo(packageName, 0)).toInt()
        } catch (e: Exception) {
            return
        }
        Thread {
            try {
                val nova = Atualizacao.verificar()
                if (nova != null && nova.numero > atual) {
                    runOnUiThread { mostrarAtualizacao(nova) }
                }
            } catch (e: Exception) {
                // sem internet ou sem resposta: segue sem avisar
            }
        }.start()
    }

    private fun mostrarAtualizacao(nova: Atualizacao.Nova) {
        findViewById<TextView>(R.id.texto_atualizacao).text =
            "Tem versão nova do app: ${nova.nome}"
        findViewById<Button>(R.id.botao_atualizar).setOnClickListener {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(nova.link)))
        }
        findViewById<View>(R.id.caixa_atualizacao).visibility = View.VISIBLE
    }

    // ---------- Achar a impressora na rede ----------

    private fun procurar() {
        pararBusca()
        achouAlgo = false
        textoEstado.text = "Procurando a impressora no Wi-Fi..."
        val gerente = getSystemService(Context.NSD_SERVICE) as NsdManager
        nsd = gerente
        val ouvinte = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(tipo: String) {}

            override fun onServiceFound(servico: NsdServiceInfo) {
                try {
                    gerente.resolveService(servico, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo, erro: Int) {}
                        override fun onServiceResolved(info: NsdServiceInfo) {
                            achou(info)
                        }
                    })
                } catch (e: Exception) {
                    // outra busca já está resolvendo; tudo bem
                }
            }

            override fun onServiceLost(servico: NsdServiceInfo) {}
            override fun onDiscoveryStopped(tipo: String) {}

            override fun onStartDiscoveryFailed(tipo: String, erro: Int) {
                runOnUiThread {
                    textoEstado.text = "Não consegui procurar. Digite o número (IP) da impressora."
                }
            }

            override fun onStopDiscoveryFailed(tipo: String, erro: Int) {}
        }
        descoberta = ouvinte
        try {
            gerente.discoverServices("_ipp._tcp", NsdManager.PROTOCOL_DNS_SD, ouvinte)
        } catch (e: Exception) {
            textoEstado.text = "Não consegui procurar. Digite o número (IP) da impressora."
            return
        }
        handler.postDelayed({
            if (descoberta === ouvinte) {
                pararBusca()
                if (!achouAlgo) {
                    textoEstado.text =
                        "Não achei. Confira se o celular e a impressora estão no mesmo Wi-Fi."
                }
            }
        }, 12000)
    }

    private fun achou(info: NsdServiceInfo) {
        val endereco = info.host?.hostAddress ?: return
        if (endereco.contains(":")) return
        if (achouAlgo) return
        achouAlgo = true
        val rp = info.attributes["rp"]?.toString(Charsets.UTF_8)
        runOnUiThread {
            porta = if (info.port > 0) info.port else 631
            caminho = if (!rp.isNullOrEmpty()) rp.trimStart('/') else "ipp/print"
            campoIp.setText(endereco)
            pararBusca()
            conectar()
        }
    }

    private fun pararBusca() {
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

    // ---------- Falar com a impressora ----------

    private fun conectar() {
        val ip = campoIp.text.toString().trim()
        if (ip.isEmpty()) {
            Toast.makeText(this, "Toque em Procurar ou digite o IP.", Toast.LENGTH_SHORT).show()
            return
        }
        conectada = false
        textoEstado.text = "Conectando..."
        textoInfo.text = ""
        Thread {
            try {
                val r = IppCliente.obterAtributos(ip, porta, caminho)
                runOnUiThread { mostrarImpressora(ip, r) }
            } catch (e: Exception) {
                runOnUiThread {
                    textoEstado.text =
                        "Não consegui falar com a impressora. Confira o Wi-Fi e o número (IP)."
                }
            }
        }.start()
    }

    private fun mostrarImpressora(ip: String, r: IppResposta) {
        if (!r.deuCerto) {
            textoEstado.text = "A impressora respondeu com erro (código ${r.status})."
            return
        }
        conectada = true
        getSharedPreferences("print_studio", Context.MODE_PRIVATE)
            .edit().putString("ip", ip).apply()

        val nome = r.texto("printer-make-and-model") ?: r.texto("printer-name") ?: "Impressora"
        val situacao = when (r.numeros("printer-state").firstOrNull()) {
            3 -> "pronta"
            4 -> "imprimindo"
            5 -> "parada"
            else -> "conectada"
        }
        textoEstado.text = "Conectada: $nome ($situacao)"

        val nomesTinta = r.textos("marker-names")
        val niveis = r.numeros("marker-levels")
        val linhas = ArrayList<String>()
        for (i in niveis.indices) {
            if (niveis[i] in 0..100) {
                val n = if (i < nomesTinta.size) nomesTinta[i] else "tinta ${i + 1}"
                linhas.add("$n: ${niveis[i]}%")
            }
        }
        textoInfo.text = if (linhas.isEmpty()) "" else "Tinta: " + linhas.joinToString(" | ")

        val chaves = r.textos("media-type-supported")
        if (chaves.isNotEmpty()) {
            val lista = ArrayList<Tipo>()
            lista.add(Tipo("Automático (a impressora decide)", null))
            for (c in chaves) {
                lista.add(Tipo(nomesDeTipo[c] ?: c, c))
            }
            spTipo.adapter = adaptador(lista)
        }
    }

    // ---------- Foto ----------

    private fun abrirFoto(uri: Uri) {
        val bitmap = lerFotoReduzida(uri, 4000)
        if (bitmap == null) {
            Toast.makeText(this, "Não consegui abrir essa foto.", Toast.LENGTH_LONG).show()
            return
        }
        foto = bitmap
        findViewById<ImageView>(R.id.previa).setImageBitmap(bitmap)
        textoResultado.text = "Foto pronta."
    }

    // Lê a foto em tamanho menor para o celular não travar com fotos enormes.
    private fun lerFotoReduzida(uri: Uri, ladoMaximo: Int): Bitmap? {
        return try {
            val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, medidas)
            }
            var reducao = 1
            while (medidas.outWidth / reducao > ladoMaximo ||
                medidas.outHeight / reducao > ladoMaximo
            ) {
                reducao *= 2
            }
            val opcoes = BitmapFactory.Options().apply { inSampleSize = reducao }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opcoes)
            }
        } catch (e: Exception) {
            null
        }
    }

    // ---------- Imprimir ----------

    private fun imprimir() {
        val original = foto
        if (original == null) {
            Toast.makeText(this, "Escolha uma foto primeiro.", Toast.LENGTH_SHORT).show()
            return
        }
        if (!conectada) {
            Toast.makeText(this, "Conecte a impressora primeiro.", Toast.LENGTH_SHORT).show()
            return
        }
        val ip = campoIp.text.toString().trim()
        val papel = spPapel.selectedItem as Papel
        val tipo = spTipo.selectedItem as Tipo
        val qualidade = spQualidade.selectedItem as Qualidade
        val colorido = spCor.selectedItemPosition == 0
        val copias = (campoCopias.text.toString().toIntOrNull() ?: 1).coerceIn(1, 99)

        val opcoes = OpcoesImpressao(
            nomeMedia = papel.media,
            larguraCentMm = papel.largura,
            alturaCentMm = papel.altura,
            tipoPapel = tipo.chave,
            qualidade = qualidade.valor,
            colorido = colorido,
            semBorda = chaveSemBorda.isChecked,
            copias = copias
        )

        botaoImprimir.isEnabled = false
        textoResultado.text = "Enviando para a impressora..."

        Thread {
            try {
                var imagem = original
                // O papel é sempre em pé; se a foto está deitada, giramos ela.
                if (imagem.width > imagem.height) {
                    val m = Matrix()
                    m.postRotate(90f)
                    imagem = Bitmap.createBitmap(imagem, 0, 0, imagem.width, imagem.height, m, true)
                }
                val saida = ByteArrayOutputStream()
                imagem.compress(Bitmap.CompressFormat.JPEG, 95, saida)
                val r = IppCliente.imprimir(ip, porta, caminho, saida.toByteArray(), opcoes)
                runOnUiThread {
                    botaoImprimir.isEnabled = true
                    textoResultado.text = if (r.deuCerto) {
                        "Pronto! A foto foi enviada para a impressora."
                    } else {
                        "A impressora recusou (código ${r.status}). " +
                            (r.texto("status-message") ?: "")
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    botaoImprimir.isEnabled = true
                    textoResultado.text = "Não consegui enviar. Confira o Wi-Fi e tente de novo."
                }
            }
        }.start()
    }
}
