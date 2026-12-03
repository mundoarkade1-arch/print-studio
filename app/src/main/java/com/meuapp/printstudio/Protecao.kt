package com.meuapp.printstudio

import android.content.Context
import android.content.SharedPreferences
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

// O certificado da impressora mudou desde a primeira conexão.
class CertificadoMudouException : Exception("o certificado da impressora mudou")

// Conversa protegida (https) com a impressora.
// Na primeira vez, o app guarda a "impressão digital" do certificado da impressora.
// Nas próximas vezes, só aceita o mesmo certificado. Se mudar, o app para.
// Se a impressora não fala https, o app usa http comum e mostra "sem criptografia".
object Protecao {

    @Volatile
    private var app: Context? = null

    // "ip:porta" -> a impressora aceitou https?
    private val resultados = HashMap<String, Boolean>()

    fun iniciar(c: Context) {
        app = c.applicationContext
    }

    private fun prefs(): SharedPreferences? =
        app?.getSharedPreferences("print_studio", Context.MODE_PRIVATE)

    private fun impressaoDigital(cert: X509Certificate): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
        return hash.joinToString("") { "%02x".format(it) }
    }

    // Confere o certificado da impressora pela impressão digital guardada.
    class Confianca(private val chave: String) : X509TrustManager {
        @Volatile
        var mudou = false

        override fun checkClientTrusted(cadeia: Array<X509Certificate>, tipo: String) {
            throw CertificateException("nao usado")
        }

        override fun checkServerTrusted(cadeia: Array<X509Certificate>, tipo: String) {
            if (cadeia.isEmpty()) throw CertificateException("sem certificado")
            val atual = Protecao.impressaoDigital(cadeia[0])
            val p = Protecao.prefs() ?: throw CertificateException("sem armazenamento")
            val guardada = p.getString("cert_$chave", null)
            if (guardada == null) {
                p.edit().putString("cert_$chave", atual).apply()
            } else if (guardada != atual) {
                mudou = true
                throw CertificateException("certificado diferente do guardado")
            }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
    }

    fun preparar(host: String, porta: Int): Pair<SSLSocketFactory, Confianca> {
        val confianca = Confianca("${host}_$porta")
        val contexto = SSLContext.getInstance("TLS")
        contexto.init(null, arrayOf<TrustManager>(confianca), null)
        return Pair(contexto.socketFactory, confianca)
    }

    // Testa uma vez se a impressora aceita https. Lembra a resposta.
    fun httpsDisponivel(host: String, porta: Int): Boolean {
        val chave = "$host:$porta"
        synchronized(resultados) {
            val ja = resultados[chave]
            if (ja != null) return ja
        }
        val preparo = preparar(host, porta)
        val confianca = preparo.second
        var ok = false
        try {
            val socket = preparo.first.createSocket() as SSLSocket
            try {
                socket.connect(InetSocketAddress(host, porta), 3000)
                socket.soTimeout = 3000
                socket.startHandshake()
                ok = true
            } finally {
                try {
                    socket.close()
                } catch (e: Exception) {
                }
            }
        } catch (e: Exception) {
            if (confianca.mudou) throw CertificadoMudouException()
            ok = false
        }
        synchronized(resultados) { resultados[chave] = ok }
        return ok
    }

    fun protegida(host: String, porta: Int): Boolean =
        synchronized(resultados) { resultados["$host:$porta"] == true }

    // Apaga os certificados guardados (usado em "Esquecer impressora").
    fun esquecerTudo() {
        val p = prefs()
        if (p != null) {
            val e = p.edit()
            for (k in p.all.keys) {
                if (k.startsWith("cert_")) e.remove(k)
            }
            e.apply()
        }
        synchronized(resultados) { resultados.clear() }
    }
}
