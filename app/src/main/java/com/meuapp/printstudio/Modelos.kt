package com.meuapp.printstudio

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Papel(val nome: String, val media: String, val largura: Int, val altura: Int) {
    val larguraCm: Float get() = largura / 1000f
    val alturaCm: Float get() = altura / 1000f
    override fun toString(): String = nome
}

class Tipo(val nome: String, val chave: String?) {
    override fun toString(): String = nome
}

class Qualidade(val nome: String, val valor: Int) {
    override fun toString(): String = nome
}

class Quadro(
    val nome: String,
    val larguraCm: Float,
    val alturaCm: Float,
    val papelDireto: Papel?
) {
    override fun toString(): String = nome
}

class Estilo(val nome: String, val brilho: Int, val contraste: Int, val saturacao: Int, val temperatura: Int)

object Catalogo {
    val papeis: List<Papel> = listOf(
        Papel("10x15 cm (foto)", "na_index-4x6_4x6in", 10160, 15240),
        Papel("13x18 cm (foto)", "na_5x7_5x7in", 12700, 17780),
        Papel("A6", "iso_a6_105x148mm", 10500, 14800),
        Papel("A5", "iso_a5_148x210mm", 14800, 21000),
        Papel("A4", "iso_a4_210x297mm", 21000, 29700),
        Papel("Carta", "na_letter_8.5x11in", 21590, 27940)
    )

    val a4: Papel = papeis[4]

    val papeisDocumento: List<Papel> = listOf(papeis[4], papeis[5], papeis[3])

    val quadros: List<Quadro> = listOf(
        Quadro("10x15 cm", 10f, 15f, papeis[0]),
        Quadro("13x18 cm", 13f, 18f, papeis[1]),
        Quadro("15x21 cm", 15f, 21f, null),
        Quadro("18x24 cm", 18f, 24f, null),
        Quadro("20x25 cm", 20f, 25f, null),
        Quadro("A4 (21x29,7 cm)", 21f, 29.7f, papeis[4])
    )

    val estilos: List<Estilo> = listOf(
        Estilo("Original", 0, 0, 0, 0),
        Estilo("Vívido", 0, 15, 40, 0),
        Estilo("Quente", 5, 0, 10, 40),
        Estilo("Frio", 0, 0, 0, -40),
        Estilo("Suave", 10, -15, -10, 0),
        Estilo("Preto e branco", 0, 15, -100, 0)
    )

    private val nomesDeTipo: Map<String, String> = mapOf(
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

    fun nomeDoTipo(chave: String): String = nomesDeTipo[chave] ?: chave

    val tiposPadrao: List<Tipo> = listOf(
        Tipo("Automático (a impressora decide)", null),
        Tipo("Papel comum", "stationery"),
        Tipo("Foto brilhante", "photographic-glossy"),
        Tipo("Foto fosco", "photographic-matte")
    )

    val qualidades: List<Qualidade> = listOf(
        Qualidade("Rascunho", 3),
        Qualidade("Normal", 4),
        Qualidade("Alta", 5)
    )
}

class Ajustes {
    var brilho = 0
    var contraste = 0
    var saturacao = 0
    var temperatura = 0
    var giro = 0
    var espelho = false

    fun zerarCores() {
        brilho = 0
        contraste = 0
        saturacao = 0
        temperatura = 0
    }
}

// Tudo o que o usuário está preparando para imprimir agora.
// modo: "foto", "quadro" ou "doc"
class Trabalho(val modo: String) {
    var fonte: Bitmap? = null
    var miniatura: Bitmap? = null
    var papel: Papel = Catalogo.papeis[0]
    var quadro: Quadro = Catalogo.quadros[0]
    var marcas = true
    var deitado = false
    val ajustes = Ajustes()
    var ox = 0.5f
    var oy = 0.5f
    var tipo: Tipo? = null
    var qualidade = 5
    var colorido = true
    var semBorda = true
    var copias = 1

    var docUri: Uri? = null
    var docPdf = false
    var docNome = ""
    var docPaginas = 1
    var de = 1
    var ate = 1

    fun usaFolhaComMarcas(): Boolean = modo == "quadro" && quadro.papelDireto == null

    fun papelDaFolha(): Papel = if (modo == "quadro") (quadro.papelDireto ?: Catalogo.a4) else papel

    private fun lado1(): Float = if (modo == "quadro") quadro.larguraCm else papel.larguraCm
    private fun lado2(): Float = if (modo == "quadro") quadro.alturaCm else papel.alturaCm

    fun larguraFinalCm(): Float = if (deitado) maxOf(lado1(), lado2()) else minOf(lado1(), lado2())
    fun alturaFinalCm(): Float = if (deitado) minOf(lado1(), lado2()) else maxOf(lado1(), lado2())

    fun razao(): Float? = if (modo == "doc") null else larguraFinalCm() / alturaFinalCm()

    fun descricao(): String = when (modo) {
        "foto" -> "Foto ${papel.nome}"
        "quadro" -> "Quadro ${quadro.nome}"
        else -> "Documento $docNome"
    }
}

class Tinta(val nome: String, val nivel: Int, val cor: Int)

class Sessao {
    var ip = ""
    var porta = 631
    var caminho = "ipp/print"
    var conectada = false
    var protegida = false
    var nomeImpressora = ""
    var situacao = ""
    var mensagem = "Toque em Procurar para achar a impressora."
    var tintas: List<Tinta> = emptyList()
    var tipos: List<Tipo> = Catalogo.tiposPadrao
    var versaoAtual = 0
    var versaoNome = ""
    var atualizacao: Atualizacao.Nova? = null
    var trabalho: Trabalho = Trabalho("foto")
}

object Historico {
    private const val CHAVE = "historico"

    private fun prefs(c: Context) = c.getSharedPreferences("print_studio", Context.MODE_PRIVATE)

    fun listar(c: Context): List<String> {
        val t = prefs(c).getString(CHAVE, "") ?: ""
        return if (t.isEmpty()) emptyList() else t.split("\n")
    }

    fun adicionar(c: Context, texto: String) {
        val data = SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR")).format(Date())
        val limpo = texto.replace("\n", " ")
        val nova = listOf("$data - $limpo") + listar(c)
        prefs(c).edit().putString(CHAVE, nova.take(30).joinToString("\n")).apply()
    }

    fun limpar(c: Context) {
        prefs(c).edit().remove(CHAVE).apply()
    }
}
