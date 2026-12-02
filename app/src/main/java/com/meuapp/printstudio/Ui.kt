package com.meuapp.printstudio

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial

// Peças prontas para montar as telas.
object Ui {

    // Cores do visual (azul e cinza-claro, parecido com o app da HP).
    val FUNDO: Int = Color.parseColor("#DFE1EE")
    val BRANCO: Int = Color.WHITE
    val CARTAO_SUAVE: Int = Color.parseColor("#F2F2F8")
    val PRIMARIA: Int = Color.parseColor("#4558F5")
    val TEXTO: Int = Color.parseColor("#26283A")
    val SUBTEXTO: Int = Color.parseColor("#5F6173")
    val TRILHO: Int = Color.parseColor("#DADBE6")
    val CIRCULO: Int = Color.parseColor("#CFD1DE")
    val ICONE_FUNDO: Int = Color.parseColor("#E8EAFF")
    val BORDA: Int = Color.parseColor("#55566A")

    fun arredondado(c: Context, cor: Int, raioDp: Float): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(cor)
        g.cornerRadius = dp(c, raioDp.toInt()).toFloat()
        return g
    }

    // Botão redondo cinza com um ícone (voltar, configurações).
    fun botaoRedondo(c: Context, icone: Int, descricao: String, acao: () -> Unit): ImageView {
        val v = ImageView(c)
        v.setImageResource(icone)
        v.setColorFilter(TEXTO)
        v.contentDescription = descricao
        val p = dp(c, 12)
        v.setPadding(p, p, p, p)
        val fundo = GradientDrawable()
        fundo.shape = GradientDrawable.OVAL
        fundo.setColor(CIRCULO)
        v.background = fundo
        v.setOnClickListener { acao() }
        v.layoutParams = LinearLayout.LayoutParams(dp(c, 48), dp(c, 48))
        return v
    }

    // Cartão branco com título, explicação e um ícone do lado direito.
    fun cartaoAcao(c: Context, icone: Int, titulo: String, sub: String, acao: () -> Unit): View {
        val l = LinearLayout(c)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        val p = dp(c, 20)
        l.setPadding(p, p, p, p)
        l.minimumHeight = dp(c, 96)
        l.background = RippleDrawable(
            ColorStateList.valueOf(Color.parseColor("#224558F5")),
            arredondado(c, BRANCO, 28f),
            arredondado(c, BRANCO, 28f)
        )
        l.isClickable = true
        l.setOnClickListener { acao() }

        val textos = LinearLayout(c)
        textos.orientation = LinearLayout.VERTICAL
        val t = TextView(c)
        t.text = titulo
        t.textSize = 20f
        t.setTextColor(TEXTO)
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL))
        val s = TextView(c)
        s.text = sub
        s.textSize = 15f
        s.setTextColor(SUBTEXTO)
        s.setPadding(0, dp(c, 4), 0, 0)
        textos.addView(t)
        textos.addView(s)
        l.addView(textos, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val caixa = FrameLayout(c)
        caixa.background = arredondado(c, ICONE_FUNDO, 18f)
        val img = ImageView(c)
        img.setImageResource(icone)
        img.setColorFilter(PRIMARIA)
        caixa.addView(img, FrameLayout.LayoutParams(dp(c, 28), dp(c, 28), Gravity.CENTER))
        val lpCaixa = LinearLayout.LayoutParams(dp(c, 56), dp(c, 56))
        lpCaixa.marginStart = dp(c, 12)
        l.addView(caixa, lpCaixa)

        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(c, 12)
        l.layoutParams = lp
        return l
    }

    fun dp(c: Context, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()

    fun coluna(c: Context): LinearLayout {
        val l = LinearLayout(c)
        l.orientation = LinearLayout.VERTICAL
        val p = dp(c, 20)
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

    fun texto(c: Context, t: String, tamanho: Float = 16f, cor: Int = TEXTO): TextView {
        val v = TextView(c)
        v.text = t
        v.textSize = tamanho
        v.setTextColor(cor)
        v.setPadding(0, dp(c, 4), 0, dp(c, 4))
        return v
    }

    fun secao(c: Context, t: String): TextView {
        val v = TextView(c)
        v.text = t
        v.textSize = 18f
        v.setTextColor(TEXTO)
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
        b.cornerRadius = dp(c, 28)
        b.setOnClickListener { acao() }
        b.layoutParams = parametros(c)
        return b
    }

    fun botaoGrande(c: Context, t: String, acao: () -> Unit): MaterialButton {
        val b = botao(c, t, acao)
        b.textSize = 18f
        b.minimumHeight = dp(c, 60)
        return b
    }

    // Botão pequeno para ficar numa linha. Com peso, divide o espaço igualmente.
    fun botaoPequeno(c: Context, t: String, comPeso: Boolean, acao: () -> Unit): MaterialButton {
        val b = MaterialButton(c)
        b.text = t
        b.cornerRadius = dp(c, 20)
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


// Uma barrinha de tinta: fundo cinza e a cor subindo de baixo até o nível.
class BarraTinta(c: Context, private val cor: Int, private val nivel: Int) : View(c) {
    private val pincel = Paint(Paint.ANTI_ALIAS_FLAG)
    private val caminho = Path()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        caminho.reset()
        caminho.addRoundRect(RectF(0f, 0f, w, h), w / 2f, w / 2f, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(caminho)
        pincel.color = Ui.TRILHO
        canvas.drawRect(0f, 0f, w, h, pincel)
        pincel.color = cor
        val topo = h * (1f - nivel.coerceIn(0, 100) / 100f)
        canvas.drawRect(0f, topo, w, h, pincel)
        canvas.restore()
    }
}
