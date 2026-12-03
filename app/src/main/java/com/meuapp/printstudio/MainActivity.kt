package com.meuapp.printstudio

import android.content.Context
import android.content.res.ColorStateList
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File

class MainActivity : AppCompatActivity() {

    val sessao = Sessao()
    lateinit var rede: Rede

    private val pilha = ArrayList<Pagina>()
    private lateinit var barraTitulo: TextView
    private lateinit var barraPasso: TextView
    private lateinit var barraProgresso: ProgressBar
    private lateinit var botaoVoltar: View
    private lateinit var barra: LinearLayout
    private var avisouAtualizacao = false
    private lateinit var conteudo: FrameLayout

    private var aoEscolher: ((Uri) -> Unit)? = null

    private val seletorDeArquivo =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            val depois = aoEscolher
            aoEscolher = null
            if (uri != null && depois != null) depois(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        rede = Rede(this)
        Protecao.iniciar(this)

        val raiz = LinearLayout(this)
        raiz.orientation = LinearLayout.VERTICAL
        raiz.setBackgroundColor(Ui.FUNDO)

        barra = LinearLayout(this)
        barra.orientation = LinearLayout.HORIZONTAL
        barra.gravity = Gravity.CENTER_VERTICAL
        barra.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 20), Ui.dp(this, 8))

        botaoVoltar = Ui.botaoRedondo(this, R.drawable.ic_voltar, "Voltar") { voltar() }
        val lpVoltar = LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48))
        lpVoltar.marginEnd = Ui.dp(this, 14)
        botaoVoltar.layoutParams = lpVoltar

        val bloco = LinearLayout(this)
        bloco.orientation = LinearLayout.VERTICAL
        barraTitulo = TextView(this)
        barraTitulo.textSize = 22f
        barraTitulo.setTextColor(Ui.TEXTO)
        barraTitulo.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        barraPasso = TextView(this)
        barraPasso.textSize = 14f
        barraPasso.setTextColor(Ui.SUBTEXTO)
        bloco.addView(barraTitulo)
        bloco.addView(barraPasso)

        barra.addView(botaoVoltar)
        barra.addView(bloco, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        conteudo = FrameLayout(this)

        barraProgresso = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        barraProgresso.progressTintList = ColorStateList.valueOf(Ui.PRIMARIA)
        barraProgresso.progressBackgroundTintList = ColorStateList.valueOf(Ui.TRILHO)
        barraProgresso.visibility = View.GONE
        val lpProgresso = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            Ui.dp(this, 4)
        )
        lpProgresso.setMargins(Ui.dp(this, 20), 0, Ui.dp(this, 20), Ui.dp(this, 4))

        raiz.addView(barra)
        raiz.addView(barraProgresso, lpProgresso)
        raiz.addView(conteudo, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        // Android 15 desenha o app por baixo das barras do sistema. Aqui damos o espaço.
        ViewCompat.setOnApplyWindowInsetsListener(raiz) { v, insets ->
            val b = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(b.left, b.top, b.right, b.bottom)
            WindowInsetsCompat.CONSUMED
        }
        setContentView(raiz)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                voltar()
            }
        })

        val prefs = getSharedPreferences("print_studio", Context.MODE_PRIVATE)
        val portaSalva = prefs.getInt("porta", 631)
        sessao.porta = if (Seguranca.portaValida(portaSalva)) portaSalva else 631
        val caminhoSalvo = prefs.getString("caminho", "ipp/print") ?: "ipp/print"
        sessao.caminho = if (Seguranca.caminhoValido(caminhoSalvo)) caminhoSalvo else "ipp/print"
        sessao.ip = prefs.getString("ip", "") ?: ""

        try {
            val info = packageManager.getPackageInfo(packageName, 0)
            sessao.versaoAtual = PackageInfoCompat.getLongVersionCode(info).toInt()
            sessao.versaoNome = info.versionName ?: ""
        } catch (e: Exception) {
            sessao.versaoNome = ""
        }

        pilha.add(PaginaInicio(this))
        mostrarTopo()

        if (sessao.ip.isNotEmpty()) rede.conectar(sessao.ip)
        procurarAtualizacao(false)
    }

    override fun onDestroy() {
        rede.pararBusca()
        super.onDestroy()
    }

    // ---------- Trocar de página ----------

    fun ir(p: Pagina) {
        pilha.add(p)
        mostrarTopo()
    }

    fun voltar() {
        if (pilha.size > 1) {
            pilha.removeAt(pilha.size - 1)
            mostrarTopo()
        } else {
            finish()
        }
    }

    fun inicio() {
        while (pilha.size > 1) pilha.removeAt(pilha.size - 1)
        mostrarTopo()
    }

    fun mostrarTopo() {
        val p = pilha.lastOrNull() ?: return
        barra.visibility = if (p.semBarra) View.GONE else View.VISIBLE
        barraTitulo.text = p.titulo
        barraPasso.text = p.passo
        barraPasso.visibility = if (p.passo.isEmpty()) View.GONE else View.VISIBLE
        botaoVoltar.visibility = if (pilha.size > 1) View.VISIBLE else View.GONE

        // Barra de progresso dos passos ("Passo 2 de 4").
        val achado = Regex("(\\d+)\\D+(\\d+)").find(p.passo)
        if (achado != null && !p.semBarra) {
            barraProgresso.max = achado.groupValues[2].toIntOrNull() ?: 1
            barraProgresso.progress = achado.groupValues[1].toIntOrNull() ?: 0
            barraProgresso.visibility = View.VISIBLE
        } else {
            barraProgresso.visibility = View.GONE
        }
        conteudo.removeAllViews()
        val rolagem = ScrollView(this)
        rolagem.addView(p.criar())
        conteudo.addView(rolagem)
    }

    fun atualizarSeAtualizavel() {
        val p = pilha.lastOrNull() ?: return
        if (p.atualizavel) mostrarTopo()
    }

    // ---------- Pequenas ajudas ----------

    fun avisar(texto: String) {
        Toast.makeText(this, texto, Toast.LENGTH_LONG).show()
    }

    fun abrirLink(link: String) {
        if (!link.startsWith("https://github.com/mundoarkade1-arch/print-studio/")) {
            avisar("Link recusado por segurança.")
            return
        }
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
    }

    private fun escolher(tipos: Array<String>, depois: (Uri) -> Unit) {
        aoEscolher = depois
        seletorDeArquivo.launch(tipos)
    }

    // ---------- Começar um trabalho ----------

    fun comecarFoto() {
        sessao.trabalho = Trabalho("foto")
        Config.aplicar(this, sessao.trabalho)
        escolher(arrayOf("image/*")) { uri ->
            carregarImagem(uri) { ir(PaginaPapel(this)) }
        }
    }

    fun comecarQuadro() {
        sessao.trabalho = Trabalho("quadro")
        Config.aplicar(this, sessao.trabalho)
        escolher(arrayOf("image/*")) { uri ->
            carregarImagem(uri) { ir(PaginaTamanhoQuadro(this)) }
        }
    }

    fun comecarDocumento() {
        escolher(arrayOf("application/pdf", "image/*")) { uri -> abrirDocumento(uri) }
    }

    private fun carregarImagem(uri: Uri, depois: () -> Unit) {
        avisar("Abrindo a foto...")
        val trabalho = sessao.trabalho
        Thread {
            val bmp = Imagem.lerReduzida(contentResolver, uri, 4000)
            runOnUiThread {
                if (bmp == null) {
                    avisar("Não consegui abrir essa foto.")
                } else {
                    trabalho.fonte = bmp
                    trabalho.miniatura = Imagem.reduzir(bmp, 1200)
                    trabalho.deitado = bmp.width > bmp.height
                    depois()
                }
            }
        }.start()
    }

    private fun nomeDoArquivo(uri: Uri): String {
        return try {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val i = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0 && cursor.moveToFirst()) cursor.getString(i) ?: "" else ""
            } ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    private fun abrirDocumento(uri: Uri) {
        val t = Trabalho("doc")
        t.qualidade = 4
        t.semBorda = false
        t.colorido = Config.colorido(this)
        t.papel = Catalogo.a4
        t.docUri = uri
        t.docNome = nomeDoArquivo(uri)
        val tipo = contentResolver.getType(uri) ?: ""
        t.docPdf = tipo == "application/pdf" || t.docNome.lowercase().endsWith(".pdf")
        sessao.trabalho = t
        avisar("Abrindo o arquivo...")
        Thread {
            var deuCerto = true
            if (t.docPdf) {
                val n = Imagem.contarPaginas(contentResolver, uri)
                if (n <= 0) {
                    deuCerto = false
                } else {
                    t.docPaginas = n
                    t.de = 1
                    t.ate = n
                }
            } else {
                val bmp = Imagem.lerReduzida(contentResolver, uri, 3500)
                if (bmp == null) {
                    deuCerto = false
                } else {
                    t.fonte = bmp
                    t.docPaginas = 1
                    t.de = 1
                    t.ate = 1
                }
            }
            runOnUiThread {
                if (deuCerto) {
                    ir(PaginaOpcoes(this))
                } else {
                    avisar("Não consegui abrir esse arquivo. Use PDF ou imagem.")
                }
            }
        }.start()
    }

    // ---------- Teste de impressão ----------

    fun imprimirTeste() {
        avisar("Enviando a página de teste...")
        Thread {
            var mensagem: String
            try {
                val papel = Catalogo.a4
                val opc = OpcoesImpressao(
                    nomeMedia = papel.media,
                    larguraCentMm = papel.largura,
                    alturaCentMm = papel.altura,
                    tipoPapel = null,
                    qualidade = 4,
                    colorido = true,
                    semBorda = false,
                    copias = 1,
                    conteudo = "auto"
                )
                val r = Impressao.enviar(sessao, Imagem.paginaTeste(), opc)
                mensagem = if (r.deuCerto) {
                    "Página de teste enviada."
                } else {
                    "A impressora recusou (código ${r.status})."
                }
            } catch (e: Exception) {
                mensagem = "Não consegui enviar. Confira o Wi-Fi."
            }
            runOnUiThread { avisar(mensagem) }
        }.start()
    }

    // ---------- Esquecer a impressora ----------

    fun esquecerImpressora() {
        sessao.ip = ""
        sessao.conectada = false
        sessao.protegida = false
        Protecao.esquecerTudo()
        sessao.nomeImpressora = ""
        sessao.situacao = ""
        sessao.tintas = emptyList()
        sessao.tipos = Catalogo.tiposPadrao
        sessao.mensagem = "Toque em Procurar para achar a impressora."
        getSharedPreferences("print_studio", Context.MODE_PRIVATE).edit().remove("ip").apply()
        avisar("Impressora esquecida.")
        mostrarTopo()
    }

    // ---------- Atualização do app ----------

    fun procurarAtualizacao(avisarResultado: Boolean) {
        Thread {
            try {
                val nova = Atualizacao.verificar()
                runOnUiThread {
                    if (nova != null && nova.numero > sessao.versaoAtual) {
                        sessao.atualizacao = nova
                        atualizarSeAtualizavel()
                        if (avisarResultado || (Config.avisarAtualizacao(this) && !avisouAtualizacao)) {
                            avisouAtualizacao = true
                            perguntarAtualizar(nova)
                        }
                    } else if (avisarResultado) {
                        avisar("Você já está na versão mais nova.")
                    }
                }
            } catch (e: Exception) {
                if (avisarResultado) runOnUiThread { avisar("Não consegui verificar. Confira a internet.") }
            }
        }.start()
    }

    private fun perguntarAtualizar(nova: Atualizacao.Nova) {
        if (isFinishing || isDestroyed) return
        AlertDialog.Builder(this)
            .setTitle("Versão nova: ${nova.nome}")
            .setMessage("Quer baixar e instalar agora? Leva poucos segundos.")
            .setPositiveButton("Atualizar") { _, _ -> instalarAtualizacao(nova) }
            .setNegativeButton("Depois", null)
            .show()
    }

    // Baixa o APK da versão nova e abre o instalador do Android.
    fun instalarAtualizacao(nova: Atualizacao.Nova) {
        if (nova.apk.isEmpty()) {
            abrirLink(nova.link)
            return
        }
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            avisar("Ligue \"Permitir deste app\", volte e toque em Atualizar de novo.")
            val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
            startActivity(i)
            return
        }
        val dialogo = AlertDialog.Builder(this)
            .setTitle("Baixando ${nova.nome}")
            .setMessage("0%")
            .setCancelable(false)
            .show()
        Thread {
            try {
                val arquivo = Atualizacao.baixar(this, nova) { pct ->
                    runOnUiThread { dialogo.setMessage("$pct%") }
                }
                runOnUiThread {
                    dialogo.dismiss()
                    abrirInstalador(arquivo)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    dialogo.dismiss()
                    avisar("Não consegui baixar. Confira a internet e tente de novo.")
                }
            }
        }.start()
    }

    private fun abrirInstalador(arquivo: File) {
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.arquivos", arquivo)
            val i = Intent(Intent.ACTION_VIEW)
            i.setDataAndType(uri, "application/vnd.android.package-archive")
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(i)
        } catch (e: Exception) {
            avisar("Não consegui abrir o instalador.")
        }
    }
}
