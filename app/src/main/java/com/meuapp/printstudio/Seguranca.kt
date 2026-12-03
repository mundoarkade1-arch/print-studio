package com.meuapp.printstudio

import java.io.ByteArrayOutputStream
import java.io.InputStream

// Regras de segurança do app.
object Seguranca {

    // A impressora nunca manda resposta grande. Acima de 1 MB, o app desiste.
    const val LIMITE_RESPOSTA = 1_048_576

    // Só aceita IP de rede de casa:
    // 10.x.x.x, 172.16 a 172.31.x.x, 192.168.x.x e 169.254.x.x.
    fun ipDaRedeLocal(ip: String): Boolean {
        val partes = ip.split(".")
        if (partes.size != 4) return false
        val n = IntArray(4)
        for (i in 0 until 4) {
            val p = partes[i]
            if (p.isEmpty() || p.length > 3 || !p.all { it in '0'..'9' }) return false
            // Zero na frente (como 010) pode ser lido como outro número. Recusa.
            if (p.length > 1 && p[0] == '0') return false
            n[i] = p.toInt()
            if (n[i] > 255) return false
        }
        return n[0] == 10 ||
            (n[0] == 172 && n[1] in 16..31) ||
            (n[0] == 192 && n[1] == 168) ||
            (n[0] == 169 && n[1] == 254)
    }

    fun portaValida(porta: Int): Boolean = porta in 1..65535

    // O caminho da impressora só pode ter letras, números, ponto, barra e traço.
    fun caminhoValido(caminho: String): Boolean =
        Regex("[A-Za-z0-9._/-]{1,64}").matches(caminho) && !caminho.contains("..")

    // Lê a resposta, mas para se ela passar do limite.
    fun lerComLimite(entrada: InputStream): ByteArray {
        val saida = ByteArrayOutputStream()
        val bloco = ByteArray(8192)
        var total = 0
        while (true) {
            val n = entrada.read(bloco)
            if (n < 0) break
            total += n
            if (total > LIMITE_RESPOSTA) {
                throw IllegalStateException("resposta grande demais")
            }
            saida.write(bloco, 0, n)
        }
        return saida.toByteArray()
    }
}
