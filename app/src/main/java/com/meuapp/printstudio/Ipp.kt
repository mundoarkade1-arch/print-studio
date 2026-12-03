package com.meuapp.printstudio

import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException

// Resposta da impressora.
class IppResposta(val status: Int, val atributos: Map<String, List<ByteArray>>) {
    val deuCerto: Boolean get() = status < 0x0100

    fun texto(nome: String): String? =
        atributos[nome]?.firstOrNull()?.toString(Charsets.UTF_8)

    fun textos(nome: String): List<String> =
        atributos[nome]?.map { it.toString(Charsets.UTF_8) } ?: emptyList()

    fun numeros(nome: String): List<Int> =
        atributos[nome]?.mapNotNull { if (it.size == 4) ByteBuffer.wrap(it).int else null }
            ?: emptyList()
}

// Tudo o que o usuário escolheu para imprimir.
class OpcoesImpressao(
    val nomeMedia: String,
    val larguraCentMm: Int,
    val alturaCentMm: Int,
    val tipoPapel: String?,
    val qualidade: Int,
    val colorido: Boolean,
    val semBorda: Boolean,
    val copias: Int,
    val conteudo: String = "photo"
)

private class Escritor {
    val saida = ByteArrayOutputStream()

    fun byte(b: Int) {
        saida.write(b)
    }

    fun curto(v: Int) {
        saida.write((v shr 8) and 0xFF)
        saida.write(v and 0xFF)
    }

    fun inteiroCru(v: Int) {
        curto((v ushr 16) and 0xFFFF)
        curto(v and 0xFFFF)
    }

    private fun bytesInt(v: Int): ByteArray = ByteArray(4) { ((v ushr (24 - 8 * it)) and 0xFF).toByte() }

    fun atributo(tag: Int, nome: String, valor: ByteArray) {
        val n = nome.toByteArray(Charsets.UTF_8)
        byte(tag)
        curto(n.size)
        saida.write(n)
        curto(valor.size)
        saida.write(valor)
    }

    fun texto(tag: Int, nome: String, valor: String) =
        atributo(tag, nome, valor.toByteArray(Charsets.UTF_8))

    fun inteiro(tag: Int, nome: String, valor: Int) = atributo(tag, nome, bytesInt(valor))

    // Coleções (usadas para tamanho e tipo do papel)
    fun inicioColecao(nome: String) {
        val n = nome.toByteArray(Charsets.UTF_8)
        byte(0x34)
        curto(n.size)
        saida.write(n)
        curto(0)
    }

    fun inicioColecaoSemNome() {
        byte(0x34)
        curto(0)
        curto(0)
    }

    fun fimColecao() {
        byte(0x37)
        curto(0)
        curto(0)
    }

    fun membro(nome: String) {
        val n = nome.toByteArray(Charsets.UTF_8)
        byte(0x4A)
        curto(0)
        curto(n.size)
        saida.write(n)
    }

    fun valor(tag: Int, v: ByteArray) {
        byte(tag)
        curto(0)
        curto(v.size)
        saida.write(v)
    }

    fun valorInt(v: Int) = valor(0x21, bytesInt(v))

    fun valorTexto(tag: Int, v: String) = valor(tag, v.toByteArray(Charsets.UTF_8))
}

object IppCliente {

    private const val OP_IMPRIMIR = 0x0002
    private const val OP_ATRIBUTOS = 0x000B

    private fun cabecalho(e: Escritor, operacao: Int, host: String, porta: Int, caminho: String) {
        e.byte(2)
        e.byte(0)
        e.curto(operacao)
        e.inteiroCru(1)
        e.byte(0x01)
        e.texto(0x47, "attributes-charset", "utf-8")
        e.texto(0x48, "attributes-natural-language", "en")
        e.texto(0x45, "printer-uri", "ipp://$host:$porta/$caminho")
    }

    private fun enviar(host: String, porta: Int, caminho: String, corpo: ByteArray): IppResposta {
        if (!Seguranca.ipDaRedeLocal(host)) {
            throw IllegalArgumentException("so aceitamos impressora da rede de casa")
        }
        if (!Seguranca.portaValida(porta) || !Seguranca.caminhoValido(caminho)) {
            throw IllegalArgumentException("endereco da impressora invalido")
        }
        // Usa https (protegido) se a impressora aceitar. Senão, usa http comum.
        val protegido = Protecao.httpsDisponivel(host, porta)
        val esquema = if (protegido) "https" else "http"
        val conexao = URL("$esquema://$host:$porta/$caminho").openConnection() as HttpURLConnection
        val confianca: Protecao.Confianca? = if (conexao is HttpsURLConnection) {
            val preparo = Protecao.preparar(host, porta)
            conexao.sslSocketFactory = preparo.first
            // A impressora não tem nome na internet. Quem garante é o certificado guardado.
            conexao.hostnameVerifier = HostnameVerifier { _, _ -> true }
            preparo.second
        } else {
            null
        }
        try {
            conexao.instanceFollowRedirects = false
            conexao.requestMethod = "POST"
            conexao.doOutput = true
            conexao.connectTimeout = 6000
            conexao.readTimeout = 120000
            conexao.setRequestProperty("Content-Type", "application/ipp")
            conexao.setFixedLengthStreamingMode(corpo.size)
            conexao.outputStream.use { it.write(corpo) }
            val codigo = conexao.responseCode
            val fluxo = if (codigo in 200..299) conexao.inputStream else conexao.errorStream
            val bytes = fluxo?.use { Seguranca.lerComLimite(it) } ?: ByteArray(0)
            return interpretar(bytes)
        } catch (e: SSLException) {
            if (confianca != null && confianca.mudou) throw CertificadoMudouException()
            throw e
        } finally {
            conexao.disconnect()
        }
    }

    private fun u16(b: ByteArray, i: Int): Int =
        ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)

    private fun interpretar(b: ByteArray): IppResposta {
        if (b.size < 8) return IppResposta(0x0500, emptyMap())
        val status = u16(b, 2)
        val atributos = LinkedHashMap<String, MutableList<ByteArray>>()
        var i = 8
        var ultimo: String? = null
        while (i < b.size) {
            val tag = b[i].toInt() and 0xFF
            i++
            if (tag == 0x03) break
            if (tag <= 0x0F) continue
            if (i + 2 > b.size) break
            val tamNome = u16(b, i)
            i += 2
            if (i + tamNome + 2 > b.size) break
            val nome = String(b, i, tamNome, Charsets.UTF_8)
            i += tamNome
            val tamValor = u16(b, i)
            i += 2
            if (i + tamValor > b.size) break
            val valor = b.copyOfRange(i, i + tamValor)
            i += tamValor
            if (tamNome > 0) ultimo = nome
            val atual = ultimo
            if (atual != null && tag != 0x4A && tag != 0x34 && tag != 0x37) {
                atributos.getOrPut(atual) { mutableListOf() }.add(valor)
            }
        }
        return IppResposta(status, atributos)
    }

    // Pergunta à impressora quem ela é, como está a tinta e quais papéis aceita.
    fun obterAtributos(host: String, porta: Int, caminho: String): IppResposta {
        val e = Escritor()
        cabecalho(e, OP_ATRIBUTOS, host, porta, caminho)
        val pedidos = listOf(
            "printer-name",
            "printer-make-and-model",
            "printer-state",
            "printer-state-reasons",
            "marker-names",
            "marker-levels",
            "marker-colors",
            "media-type-supported",
            "media-supported",
            "print-quality-supported",
            "print-color-mode-supported"
        )
        e.texto(0x44, "requested-attributes", pedidos[0])
        for (p in pedidos.drop(1)) {
            e.atributo(0x44, "", p.toByteArray(Charsets.UTF_8))
        }
        e.byte(0x03)
        return enviar(host, porta, caminho, e.saida.toByteArray())
    }

    // Manda a foto para imprimir. Se a impressora não gostar do jeito moderno
    // de escolher o papel, tenta de novo do jeito simples.
    fun imprimir(
        host: String,
        porta: Int,
        caminho: String,
        jpeg: ByteArray,
        o: OpcoesImpressao
    ): IppResposta {
        val primeira = enviarTrabalho(host, porta, caminho, jpeg, o, true)
        return if (primeira.status >= 0x0400) {
            enviarTrabalho(host, porta, caminho, jpeg, o, false)
        } else {
            primeira
        }
    }

    private fun enviarTrabalho(
        host: String,
        porta: Int,
        caminho: String,
        jpeg: ByteArray,
        o: OpcoesImpressao,
        comColecao: Boolean
    ): IppResposta {
        val e = Escritor()
        cabecalho(e, OP_IMPRIMIR, host, porta, caminho)
        e.texto(0x42, "requesting-user-name", "print-studio")
        e.texto(0x42, "job-name", "Print Studio")
        e.texto(0x49, "document-format", "image/jpeg")

        e.byte(0x02)
        e.inteiro(0x21, "copies", o.copias)
        e.inteiro(0x23, "print-quality", o.qualidade)
        e.texto(0x44, "print-color-mode", if (o.colorido) "color" else "monochrome")
        e.texto(0x44, "print-scaling", if (o.semBorda) "fill" else "fit")
        e.texto(0x44, "print-content-optimize", o.conteudo)

        if (comColecao) {
            e.inicioColecao("media-col")
            e.membro("media-size")
            e.inicioColecaoSemNome()
            e.membro("x-dimension")
            e.valorInt(o.larguraCentMm)
            e.membro("y-dimension")
            e.valorInt(o.alturaCentMm)
            e.fimColecao()
            if (o.tipoPapel != null) {
                e.membro("media-type")
                e.valorTexto(0x44, o.tipoPapel)
            }
            if (o.semBorda) {
                e.membro("media-top-margin")
                e.valorInt(0)
                e.membro("media-bottom-margin")
                e.valorInt(0)
                e.membro("media-left-margin")
                e.valorInt(0)
                e.membro("media-right-margin")
                e.valorInt(0)
            }
            e.fimColecao()
        } else {
            e.texto(0x44, "media", o.nomeMedia)
        }

        e.byte(0x03)
        e.saida.write(jpeg)
        return enviar(host, porta, caminho, e.saida.toByteArray())
    }
}
