package com.meuapp.printstudio

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

// Vê no GitHub se existe uma versão mais nova do app e baixa o APK.
object Atualizacao {

    class Nova(
        val numero: Int,
        val nome: String,
        val link: String,
        val apk: String,
        val tamanho: Long
    )

    private const val ENDERECO =
        "https://api.github.com/repos/mundoarkade1-arch/print-studio/releases/latest"

    // O APK do app é pequeno. Acima de 100 MB, algo está errado.
    private const val LIMITE_APK = 100L * 1024 * 1024

    // Só baixamos APK que venha das versões deste repositório.
    private const val ORIGEM_APK =
        "https://github.com/mundoarkade1-arch/print-studio/releases/download/"

    fun verificar(): Nova? {
        val conexao = URL(ENDERECO).openConnection() as HttpURLConnection
        try {
            conexao.connectTimeout = 8000
            conexao.readTimeout = 8000
            conexao.setRequestProperty("Accept", "application/vnd.github+json")
            conexao.setRequestProperty("User-Agent", "print-studio")
            if (conexao.responseCode != 200) return null
            val texto = conexao.inputStream.use {
                Seguranca.lerComLimite(it).toString(Charsets.UTF_8)
            }
            val json = JSONObject(texto)
            val tag = json.getString("tag_name")
            val numero = tag.substringAfterLast('.').toIntOrNull() ?: return null
            val link = json.getString("html_url")

            var apk = ""
            var tamanho = 0L
            val arquivos = json.optJSONArray("assets")
            if (arquivos != null) {
                for (i in 0 until arquivos.length()) {
                    val item = arquivos.getJSONObject(i)
                    if (item.optString("name").endsWith(".apk")) {
                        apk = item.optString("browser_download_url")
                        tamanho = item.optLong("size")
                        break
                    }
                }
            }
            return Nova(numero, tag.removePrefix("v"), link, apk, tamanho)
        } finally {
            conexao.disconnect()
        }
    }

    // Baixa o APK para a pasta temporária do app. Avisa o progresso de 0 a 100.
    fun baixar(c: Context, nova: Nova, progresso: (Int) -> Unit): File {
        if (!nova.apk.startsWith(ORIGEM_APK)) {
            throw IllegalStateException("endereco de download nao confiavel")
        }
        val pasta = File(c.cacheDir, "atualizacoes")
        pasta.mkdirs()
        pasta.listFiles()?.forEach { it.delete() }
        val destino = File(pasta, "print-studio.apk")

        val conexao = URL(nova.apk).openConnection() as HttpURLConnection
        try {
            conexao.connectTimeout = 15000
            conexao.readTimeout = 30000
            conexao.setRequestProperty("User-Agent", "print-studio")
            if (conexao.responseCode != 200) {
                throw IllegalStateException("codigo ${conexao.responseCode}")
            }
            val total = if (conexao.contentLengthLong > 0) conexao.contentLengthLong else nova.tamanho
            if (total > LIMITE_APK) {
                throw IllegalStateException("arquivo grande demais")
            }
            conexao.inputStream.use { entrada ->
                destino.outputStream().use { saida ->
                    val bloco = ByteArray(32768)
                    var lidos = 0L
                    var ultimo = -1
                    while (true) {
                        val n = entrada.read(bloco)
                        if (n < 0) break
                        saida.write(bloco, 0, n)
                        lidos += n
                        if (lidos > LIMITE_APK) {
                            throw IllegalStateException("arquivo grande demais")
                        }
                        if (total > 0) {
                            val pct = (lidos * 100 / total).toInt().coerceIn(0, 100)
                            if (pct != ultimo) {
                                ultimo = pct
                                progresso(pct)
                            }
                        }
                    }
                }
            }
            // Confere se o arquivo chegou inteiro.
            if (nova.tamanho > 0 && destino.length() != nova.tamanho) {
                destino.delete()
                throw IllegalStateException("arquivo incompleto")
            }
        } finally {
            conexao.disconnect()
        }
        return destino
    }
}
