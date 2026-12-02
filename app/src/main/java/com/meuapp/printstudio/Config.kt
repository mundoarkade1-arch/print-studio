package com.meuapp.printstudio

import android.content.Context

// Escolhas do usuário que ficam guardadas no celular.
object Config {

    private fun p(c: Context) = c.getSharedPreferences("print_studio", Context.MODE_PRIVATE)

    fun avisarAtualizacao(c: Context): Boolean = p(c).getBoolean("aviso_atualizacao", true)
    fun definirAvisarAtualizacao(c: Context, v: Boolean) {
        p(c).edit().putBoolean("aviso_atualizacao", v).apply()
    }

    fun qualidade(c: Context): Int = p(c).getInt("padrao_qualidade", 5)
    fun definirQualidade(c: Context, v: Int) {
        p(c).edit().putInt("padrao_qualidade", v).apply()
    }

    fun colorido(c: Context): Boolean = p(c).getBoolean("padrao_colorido", true)
    fun definirColorido(c: Context, v: Boolean) {
        p(c).edit().putBoolean("padrao_colorido", v).apply()
    }

    fun semBorda(c: Context): Boolean = p(c).getBoolean("padrao_sem_borda", true)
    fun definirSemBorda(c: Context, v: Boolean) {
        p(c).edit().putBoolean("padrao_sem_borda", v).apply()
    }

    fun copias(c: Context): Int = p(c).getInt("padrao_copias", 1)
    fun definirCopias(c: Context, v: Int) {
        p(c).edit().putInt("padrao_copias", v).apply()
    }

    // Põe os padrões num trabalho novo (foto ou quadro).
    fun aplicar(c: Context, t: Trabalho) {
        t.qualidade = qualidade(c)
        t.colorido = colorido(c)
        t.semBorda = semBorda(c)
        t.copias = copias(c)
    }
}
