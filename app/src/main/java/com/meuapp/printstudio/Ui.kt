package com.meuapp.printstudio

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial

// Peças prontas para montar as telas.
object Ui {

    fun dp(c: Context, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()

    fun coluna(c: Context): LinearLayout {
        val l = LinearLayout(c)
        l.orientation = LinearLayout.VERTICAL
        val p = dp(c, 16)
        l.setPadding(p, p, p, p)
        return l
    }

    fun linha(c: Context): LinearLayout {
        val l = LinearLayout(c)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        return l
    }

    fun espaco(c: Context, altura: Int): View {
        val v = View(c)
        v.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(c, altura)
        )
        return v
    }

    fun texto(c: Context, t: String, tamanho: Float = 16f): TextView {
        val v = TextView(c)
        v.text = t
        v.textSize = tamanho
        v.setPadding(0, dp(c, 4), 0, dp(c, 4))
        return v
    }

    fun secao(c: Context, t: String): TextView {
        val v = TextView(c)
        v.text = t
        v.textSize = 18f
        v.setTypeface(null, Typeface.BOLD)
        v.setPadding(0, dp(c, 20), 0, dp(c, 6))
        return v
    }

    private fun parametros(c: Context): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        p.topMargin = dp(c, 8)
        return p
    }

    fun botao(c: Context, t: String, acao: () -> Unit): MaterialButton {
        val b = MaterialButton(c)
        b.text = t
        b.setOnClickListener { acao() }
        b.layoutParams = parametros(c)
        return b
    }

    fun botaoGrande(c: Context, t: String, acao: () -> Unit): MaterialButton {
        val b = botao(c, t, acao)
        b.textSize = 18f
        b.minimumHeight = dp(c, 64)
        return b
    }

    // Botão pequeno para ficar numa linha. Com peso, divide o espaço igualmente.
    fun botaoPequeno(c: Context, t: String, comPeso: Boolean, acao: () -> Unit): MaterialButton {
        val b = MaterialButton(c)
        b.text = t
        b.setOnClickListener { acao() }
        val p = if (comPeso) {
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        } else {
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        p.setMargins(dp(c, 3), dp(c, 6), dp(c, 3), dp(c, 6))
        b.layoutParams = p
        return b
    }

    fun deslizante(
        c: Context,
        rotulo: String,
        min: Int,
        max: Int,
        valor: Int,
        aoMudar: (Int) -> Unit
    ): View {
        val caixa = LinearLayout(c)
        caixa.orientation = LinearLayout.VERTICAL
        val t = TextView(c)
        t.text = "$rotulo: $valor"
        t.textSize = 15f
        val barra = SeekBar(c)
        barra.max = max - min
        barra.progress = (valor - min).coerceIn(0, max - min)
        barra.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, deUsuario: Boolean) {
                val v = p + min
                t.text = "$rotulo: $v"
                if (deUsuario) aoMudar(v)
            }

            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        caixa.addView(t)
        caixa.addView(barra)
        return caixa
    }

    fun <T> seletor(
        c: Context,
        rotulo: String,
        itens: List<T>,
        selecionado: Int,
        aoMudar: (T) -> Unit
    ): View {
        val caixa = LinearLayout(c)
        caixa.orientation = LinearLayout.VERTICAL
        val t = TextView(c)
        t.text = rotulo
        t.textSize = 15f
        t.setPadding(0, dp(c, 10), 0, 0)
        val sp = Spinner(c)
        val adaptador = ArrayAdapter(c, android.R.layout.simple_spinner_item, itens)
        adaptador.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        sp.adapter = adaptador
        sp.setSelection(selecionado.coerceIn(0, maxOf(0, itens.size - 1)))
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                aoMudar(itens[pos])
            }

            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        caixa.addView(t)
        caixa.addView(sp)
        return caixa
    }

    fun chave(c: Context, texto: String, valor: Boolean, aoMudar: (Boolean) -> Unit): SwitchMaterial {
        val s = SwitchMaterial(c)
        s.text = texto
        s.isChecked = valor
        s.setPadding(0, dp(c, 12), 0, dp(c, 12))
        s.setOnCheckedChangeListener { _, v -> aoMudar(v) }
        return s
    }

    fun contador(
        c: Context,
        rotulo: String,
        valor: Int,
        min: Int,
        max: Int,
        aoMudar: (Int) -> Unit
    ): View {
        val l = linha(c)
        var atual = valor
        val txt = TextView(c)
        txt.textSize = 18f
        txt.gravity = Gravity.CENTER
        txt.text = "$rotulo: $atual"
        val menos = botaoPequeno(c, "-", false) {
            if (atual > min) {
                atual--
                txt.text = "$rotulo: $atual"
                aoMudar(atual)
            }
        }
        val mais = botaoPequeno(c, "+", false) {
            if (atual < max) {
                atual++
                txt.text = "$rotulo: $atual"
                aoMudar(atual)
            }
        }
        l.addView(menos)
        l.addView(txt, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        l.addView(mais)
        return l
    }
}
