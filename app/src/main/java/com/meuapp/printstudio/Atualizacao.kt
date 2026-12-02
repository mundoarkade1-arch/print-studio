package com.meuapp.printstudio

import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

// Vê no GitHub se existe uma versão mais nova do app.
object Atualizacao {

    class Nova(val numero: Int, val nome: String, val link: String)

    private const val ENDERECO =
        "https://api.github.com/repos/mundoarkade1-arch/print-studio/releases/latest"

    fun verificar(): Nova? {
        val conexao = URL(ENDERECO).openConnection() as HttpURLConnection
        try {
            conexao.connectTimeout = 8000
            conexao.readTimeout = 8000
            conexao.setRequestProperty("Accept", "application/vnd.github+json")
            conexao.setRequestProperty("User-Agent", "print-studio")
            if (conexao.responseCode != 200) return null
            val texto = conexao.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            val json = JSONObject(texto)
            val tag = json.getString("tag_name")
            val numero = tag.substringAfterLast('.').toIntOrNull() ?: return null
            val link = json.getString("html_url")
            return Nova(numero, tag.removePrefix("v"), link)
        } finally {
            conexao.disconnect()
        }
    }
}
