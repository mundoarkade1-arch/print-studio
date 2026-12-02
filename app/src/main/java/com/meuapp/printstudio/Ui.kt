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
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial

// Peças prontas para montar as telas.
//
// Regras do visual:
// - Uma única cor de destaque (azul) para o que é mais importante.
// - Cartões brancos com borda fina sobre fundo cinza muito claro.
// - Uma escala de letras: 30 (título), 19 (cartão), 18 (seção), 16 (texto), 14 (apoio).
// - Espaços em múltiplos de 4 dp. Toques com pelo menos 48 dp.
object Ui {

    // Cores
    val FUNDO: Int = Color.parseColor("#F4F5FA")
    val BRANCO: Int = Color.WHITE
    val CARTAO_SUAVE: Int = Color.parseColor("#ECEEF7")
    val PRIMARIA: Int = Color.parseColor("#4558F5")
    val TEXTO: Int = Color.parseColor("#1B1D2E")
    val SUBTEXTO: Int = Color.parseColor("#565A70")
    val TRILHO: Int = Color.parseColor("#DADCE8")
    val CIRCULO: Int = Color.parseColor("#DADCE8")
    val ICONE_FUNDO: Int = Color.parseColor("#E6E9FF")
    val BORDA: Int = Color.parseColor("#80849A")
    val LINHA: Int = Color.parseColor("#DCDFEC")
    val SUCESSO: Int = Color.parseColor("#1E7F55")
    val ALERTA: Int = Color.parseColor("#A15C00")

    // Arredondamento padrão dos cartões, em dp.
    val RAIO: Float = 20f

    private fun medio(): Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    fun arredondado(c: Context, cor: Int, raioDp: Float): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(cor)
        g.cornerRadius = dp(c, raioDp.toInt()).toFloat()
        return g
    }

    // Botão redondo branco com um ícone (voltar, configurações).
    fun botaoRedondo(c: Context, icone: Int, descricao: String, acao: () -> Unit): ImageView {
        val v = ImageView(c)
        v.setImageResource(icone)
        v.setColorFilter(TEXTO)
        v.contentDescription = descricao
        val p = dp(c, 12)
        v.setPadding(p, p, p, p)
        val fundo = GradientDrawable()
        fundo.shape = GradientDrawable.OVAL
        fundo.setColor(BRANCO)
        fundo.setStroke(dp(c, 1), LINHA)
        v.background = fundo
        v.setOnClickListener { acao() }
        v.layoutParams = LinearLayout.LayoutParams(dp(c, 48), dp(c, 48))
        return v
    }

    // Cartão com título, explicação e um ícone do lado direito.
    // Com destaque = true, fica azul. Use em uma ação só por tela.
    fun cartaoAcao(
        c: Context,
        icone: Int,
        titulo: String,
        sub: String,
        destaque: Boolean = false,
        acao: () -> Unit
    ): View {
        val l = LinearLayout(c)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        val p = dp(c, 20)
        l.setPadding(p, p, p, p)
        l.minimumHeight = dp(c, if (destaque) 112 else 88)

        val fundo = arredondado(c, if (destaque) PRIMARIA else BRANCO, RAIO)
        if (!destaque) fundo.setStroke(dp(c, 1), LINHA)
        l.background = RippleDrawable(
            ColorStateList.valueOf(Color.parseColor(if (destaque) "#33FFFFFF" else "#224558F5")),
            fundo,
            arredondado(c, BRANCO, RAIO)
        )
        l.isClickable = true
        l.setOnClickListener { acao() }

        val textos = LinearLayout(c)
        textos.orientation = LinearLayout.VERTICAL
        val t = TextView(c)
        t.text = titulo
        t.textSize = 19f
        t.setTextColor(if (destaque) Color.WHITE else TEXTO)
        t.setTypeface(medio())
        val s = TextView(c)
        s.text = sub
        s.textSize = 14f
        s.setTextColor(if (destaque) Color.WHITE else SUBTEXTO)
        s.setPadding(0, dp(c, 4), 0, 0)
        textos.addView(t)
        textos.addView(s)
        l.addView(textos, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val caixa = FrameLayout(c)
        caixa.background = arredondado(c, if (destaque) Color.parseColor("#33FFFFFF") else ICONE_FUNDO, 16f)
        val img = ImageView(c)
        img.setImageResource(icone)
        img.setColorFilter(if (destaque) Color.WHITE else PRIMARIA)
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

    // Linha de lista: título, explicação curta e uma seta. Serve para escolher uma opção.
    fun itemLista(c: Context, titulo: String, sub: String?, acao: () -> Unit): View {
        val l = LinearLayout(c)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        l.setPadding(dp(c, 18), dp(c, 14), dp(c, 14), dp(c, 14))
        l.minimumHeight = dp(c, 64)

        val fundo = arredondado(c, BRANCO, 16f)
        fundo.setStroke(dp(c, 1), LINHA)
        l.background = RippleDrawable(
            ColorStateList.valueOf(Color.parseColor("#224558F5")),
            fundo,
            arredondado(c, BRANCO, 16f)
        )
        l.isClickable = true
        l.setOnClickListener { acao() }

        val textos = LinearLayout(c)
        textos.orientation = LinearLayout.VERTICAL
        val t = TextView(c)
        t.text = titulo
        t.textSize = 17f
        t.setTextColor(TEXTO)
        t.setTypeface(medio())
        textos.addView(t)
        if (!sub.isNullOrEmpty()) {
            val s = TextView(c)
            s.text = sub
            s.textSize = 14f
            s.setTextColor(SUBTEXTO)
            s.setPadding(0, dp(c, 2), 0, 0)
            textos.addView(s)
        }
        l.addView(textos, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val seta = TextView(c)
        seta.text = "›"
        seta.textSize = 28f
        seta.setTextColor(SUBTEXTO)
        l.addView(
            seta,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(c, 8)
        l.layoutParams = lp
        return l
    }

    // Caixa branca para juntar controles que combinam (opções, ajustes, resumo).
    fun grupo(c: Context): LinearLayout {
        val l = LinearLayout(c)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 12))
        val fundo = arredondado(c, BRANCO, RAIO)
        fundo.setStroke(dp(c, 1), LINHA)
        l.background = fundo
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(c, 8)
        l.layoutParams = lp
        return l
    }

    // Campo de texto com borda e cantos arredondados.
    fun campo(c: Context, dica: String): EditText {
        val e = EditText(c)
        e.hint = dica
        e.textSize = 16f
        e.setTextColor(TEXTO)
        e.setHintTextColor(SUBTEXTO)
        val p = dp(c, 14)
        e.setPadding(p, p, p, p)
        e.minimumHeight = dp(c, 52)
        val fundo = arredondado(c, BRANCO, 14f)
        fundo.setStroke(dp(c, 1), BORDA)
        e.background = fundo
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(c, 8)
        e.layoutParams = lp
        return e
    }

    fun dp(c: Context, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()

    fun coluna(c: Context): LinearLayout {
        val l = LinearLayout(c)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(dp(c, 20), dp(c, 12), dp(c, 20), dp(c, 24))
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

    // Texto comum. Texto pequeno (até 14) fica em cinza, como apoio.
    fun texto(c: Context, t: String, tamanho: Float = 16f, cor: Int = TEXTO): TextView {
        val v = TextView(c)
        v.text = t
        v.textSize = tamanho
        v.setTextColor(if (cor == TEXTO && tamanho <= 14f) SUBTEXTO else cor)
        v.setLineSpacing(0f, 1.15f)
        v.setPadding(0, dp(c, 4), 0, dp(c, 4))
        return v
    }

    // Título de uma parte da tela.
    fun secao(c: Context, t: String): TextView {
        val v = TextView(c)
        v.text = t
        v.textSize = 18f
        v.setTextColor(TEXTO)
        v.setTypeface(medio())
        v.setPadding(0, dp(c, 24), 0, dp(c, 4))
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

    // Botão principal (azul cheio).
    fun botao(c: Context, t: String, acao: () -> Unit): MaterialButton {
        val b = MaterialButton(c)
        b.text = t
        b.cornerRadius = dp(c, 16)
        b.textSize = 16f
        b.setTypeface(medio())
        b.minimumHeight = dp(c, 52)
        b.setOnClickListener { acao() }
        b.layoutParams = parametros(c)
        return b
    }

    fun botaoGrande(c: Context, t: String, acao: () -> Unit): MaterialButton {
        val b = botao(c, t, acao)
        b.textSize = 17f
        b.minimumHeight = dp(c, 56)
        return b
    }

    // Botão secundário (só contorno). Para ações que não são a principal da tela.
    fun botaoSecundario(c: Context, t: String, acao: () -> Unit): MaterialButton {
        val b = MaterialButton(c, null, com.google.android.material.R.attr.materialButtonOutlinedStyle)
        b.text = t
        b.cornerRadius = dp(c, 16)
        b.textSize = 16f
        b.setTypeface(medio())
        b.minimumHeight = dp(c, 52)
        b.strokeWidth = dp(c, 1)
        b.strokeColor = ColorStateList.valueOf(PRIMARIA)
        b.setTextColor(PRIMARIA)
        b.setOnClickListener { acao() }
        b.layoutParams = parametros(c)
        return b
    }

    private fun paramsPequeno(c: Context, comPeso: Boolean): LinearLayout.LayoutParams {
        val p = if (comPeso) {
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        } else {
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        p.setMargins(dp(c, 4), dp(c, 6), dp(c, 4), dp(c, 6))
        return p
    }

    // Botão pequeno com contorno, para ficar numa linha. Com peso, divide o espaço igualmente.
    fun botaoPequeno(c: Context, t: String, comPeso: Boolean, acao: () -> Unit): MaterialButton {
        val b = MaterialButton(c, null, com.google.android.material.R.attr.materialButtonOutlinedStyle)
        b.text = t
        b.cornerRadius = dp(c, 14)
        b.textSize = 15f
        b.minimumHeight = dp(c, 48)
        b.minimumWidth = dp(c, 48)
        b.strokeWidth = dp(c, 1)
        b.strokeColor = ColorStateList.valueOf(BORDA)
        b.setTextColor(TEXTO)
        b.setOnClickListener { acao() }
        b.layoutParams = paramsPequeno(c, comPeso)
        return b
    }

    // Botão pequeno azul cheio, para a ação principal de uma linha.
    fun botaoPequenoCheio(c: Context, t: String, comPeso: Boolean, acao: () -> Unit): MaterialButton {
        val b = MaterialButton(c)
        b.text = t
        b.cornerRadius = dp(c, 14)
        b.textSize = 15f
        b.setTypeface(medio())
        b.minimumHeight = dp(c, 48)
        b.setOnClickListener { acao() }
        b.layoutParams = paramsPequeno(c, comPeso)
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
        t.setTextColor(TEXTO)
        t.setPadding(0, dp(c, 8), 0, 0)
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
        t.textSize = 14f
        t.setTextColor(SUBTEXTO)
        t.setPadding(0, dp(c, 12), 0, 0)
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
        s.textSize = 16f
        s.setTextColor(TEXTO)
        s.isChecked = valor
        s.minimumHeight = dp(c, 48)
        s.setPadding(0, dp(c, 8), 0, dp(c, 8))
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
        txt.textSize = 17f
        txt.setTextColor(TEXTO)
        txt.gravity = Gravity.CENTER
        txt.text = "$rotulo: $atual"
        val menos = botaoPequeno(c, "-", false) {
            if (atual > min) {
                atual--
                txt.text = "$rotulo: $atual"
                aoMudar(atual)
            }
        }
        menos.contentDescription = "Menos"
        val mais = botaoPequeno(c, "+", false) {
            if (atual < max) {
                atual++
                txt.text = "$rotulo: $atual"
                aoMudar(atual)
            }
        }
        mais.contentDescription = "Mais"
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
