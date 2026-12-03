package com.meuapp.printstudio

import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

// Cada tela do app é uma "página". Ela só desenha; o estado fica na Sessao.
abstract class Pagina(val a: MainActivity) {
    abstract val titulo: String
    open val passo: String get() = ""
    open val atualizavel: Boolean get() = false
    open val semBarra: Boolean get() = false
    abstract fun criar(): View
}

// ---------------------------------------------------------------
// Início
// ---------------------------------------------------------------
class PaginaInicio(a: MainActivity) : Pagina(a) {
    override val titulo: String get() = "Print Studio"
    override val atualizavel: Boolean get() = true
    override val semBarra: Boolean get() = true

    override fun criar(): View {
        val s = a.sessao
        val col = Ui.coluna(a)

        // Linha de cima: botão de configurações no canto direito
        val topo = Ui.linha(a)
        topo.addView(View(a), LinearLayout.LayoutParams(0, 1, 1f))
        topo.addView(Ui.botaoRedondo(a, R.drawable.ic_config, "Configurações") {
            a.ir(PaginaConfiguracoes(a))
        })
        col.addView(topo)

        val grande = TextView(a)
        grande.text = "Minha impressora"
        grande.textSize = 30f
        grande.setTextColor(Ui.TEXTO)
        grande.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        grande.setPadding(0, Ui.dp(a, 8), 0, 0)
        col.addView(grande)

        val nome = TextView(a)
        nome.text = if (s.conectada) s.nomeImpressora else "Nenhuma impressora conectada"
        nome.textSize = 17f
        nome.setTextColor(if (s.conectada) Ui.PRIMARIA else Ui.SUBTEXTO)
        nome.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 12))
        col.addView(nome)

        col.addView(cartaoTinta())
        col.addView(pilulaEstado())

        val nova = s.atualizacao
        if (nova != null && nova.numero > s.versaoAtual) {
            col.addView(bannerAtualizacao(nova))
        }

        col.addView(Ui.espaco(a, 8))
        col.addView(
            Ui.cartaoAcao(a, R.drawable.ic_foto, "Imprimir fotos", "Ajuste as cores e imprima", true) {
                a.comecarFoto()
            }
        )
        col.addView(
            Ui.cartaoAcao(a, R.drawable.ic_quadro, "Fazer quadro", "Tamanhos de quadro com marcas de corte") {
                a.comecarQuadro()
            }
        )
        col.addView(
            Ui.cartaoAcao(a, R.drawable.ic_doc, "Imprimir documentos", "PDF e imagens, escolhendo as páginas") {
                a.comecarDocumento()
            }
        )

        col.addView(Ui.espaco(a, 12))
        col.addView(Ui.itemLista(a, "Impressora e tinta", "Conectar, ver tinta e imprimir teste") {
            a.ir(PaginaImpressora(a))
        })
        col.addView(Ui.itemLista(a, "Histórico", "Veja o que você já imprimiu") {
            a.ir(PaginaHistorico(a))
        })
        col.addView(Ui.espaco(a, 24))
        return col
    }

    private fun letra(nome: String): String = when (nome) {
        "Preto" -> "K"
        "Ciano" -> "C"
        "Magenta" -> "M"
        "Amarelo" -> "Y"
        else -> nome.take(1).uppercase()
    }

    private fun cartaoTinta(): View {
        val s = a.sessao
        val temNiveis = s.conectada && s.tintas.isNotEmpty()
        val tintas: List<Tinta> = if (temNiveis) {
            s.tintas
        } else {
            listOf(
                Tinta("Preto", 0, Color.BLACK),
                Tinta("Ciano", 0, Color.parseColor("#009FD4")),
                Tinta("Magenta", 0, Color.parseColor("#E2207C")),
                Tinta("Amarelo", 0, Color.parseColor("#FFD200"))
            )
        }

        val cartao = LinearLayout(a)
        cartao.orientation = LinearLayout.VERTICAL
        val p = Ui.dp(a, 20)
        cartao.setPadding(p, p, p, p)
        val fundoTinta = Ui.arredondado(a, Ui.BRANCO, Ui.RAIO)
        fundoTinta.setStroke(Ui.dp(a, 1), Ui.LINHA)
        cartao.background = fundoTinta

        val fila = LinearLayout(a)
        fila.orientation = LinearLayout.HORIZONTAL
        for (t in tintas) {
            val coluna = LinearLayout(a)
            coluna.orientation = LinearLayout.VERTICAL
            coluna.gravity = Gravity.CENTER_HORIZONTAL
            coluna.addView(
                BarraTinta(a, t.cor, t.nivel),
                LinearLayout.LayoutParams(Ui.dp(a, 28), Ui.dp(a, 88))
            )
            val l = Ui.texto(a, letra(t.nome), 16f)
            l.gravity = Gravity.CENTER
            coluna.addView(l)
            if (temNiveis) {
                val pct = Ui.texto(a, "${t.nivel}%", 13f, Ui.SUBTEXTO)
                pct.gravity = Gravity.CENTER
                coluna.addView(pct)
            }
            fila.addView(coluna, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        cartao.addView(fila)
        cartao.addView(
            Ui.texto(
                a,
                if (temNiveis) "Níveis estimados de suprimentos" else "Conecte a impressora para ver a tinta",
                14f,
                Ui.SUBTEXTO
            )
        )

        val lpCartao = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lpCartao.topMargin = Ui.dp(a, 8)
        cartao.layoutParams = lpCartao
        return cartao
    }

    private fun pilulaEstado(): View {
        val s = a.sessao
        val conectando = s.mensagem == "Conectando..."
        val texto = when {
            s.conectada -> "Conectada - ${s.situacao}" +
                if (s.protegida) ", protegida" else ", sem criptografia"
            conectando -> "Conectando..."
            else -> "Sem conexão. Toque para conectar"
        }
        val corPonto = when {
            s.conectada -> Ui.SUCESSO
            conectando -> Ui.ALERTA
            else -> Ui.SUBTEXTO
        }
        val linha = Ui.linha(a)
        val ponto = View(a)
        val bola = GradientDrawable()
        bola.shape = GradientDrawable.OVAL
        bola.setColor(corPonto)
        ponto.background = bola
        val lpPonto = LinearLayout.LayoutParams(Ui.dp(a, 10), Ui.dp(a, 10))
        lpPonto.marginEnd = Ui.dp(a, 10)
        linha.addView(ponto, lpPonto)
        val t = TextView(a)
        t.text = texto
        t.textSize = 15f
        t.setTextColor(Ui.TEXTO)
        linha.addView(t, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        linha.minimumHeight = Ui.dp(a, 48)
        linha.setPadding(Ui.dp(a, 16), Ui.dp(a, 8), Ui.dp(a, 16), Ui.dp(a, 8))
        val borda = Ui.arredondado(a, Ui.BRANCO, 24f)
        borda.setStroke(Ui.dp(a, 1), Ui.LINHA)
        linha.background = borda
        linha.setOnClickListener { a.ir(PaginaImpressora(a)) }
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = Ui.dp(a, 12)
        linha.layoutParams = lp
        return linha
    }

    private fun bannerAtualizacao(nova: Atualizacao.Nova): View {
        val caixa = LinearLayout(a)
        caixa.orientation = LinearLayout.VERTICAL
        val p = Ui.dp(a, 20)
        caixa.setPadding(p, p, p, p)
        caixa.background = Ui.arredondado(a, Ui.PRIMARIA, Ui.RAIO)

        val t = Ui.texto(a, "Versão nova do app", 20f, Color.WHITE)
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL))
        caixa.addView(t)
        caixa.addView(
            Ui.texto(a, "A versão ${nova.nome} já está pronta. Atualize para ter as melhorias.", 16f, Color.WHITE)
        )
        val botao = Ui.botao(a, "Atualizar agora") { a.instalarAtualizacao(nova) }
        botao.backgroundTintList = ColorStateList.valueOf(Color.WHITE)
        botao.setTextColor(Ui.PRIMARIA)
        caixa.addView(botao)

        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = Ui.dp(a, 16)
        caixa.layoutParams = lp
        return caixa
    }
}

// Uma frase curta para ajudar a escolher o papel.
private fun descricaoPapel(p: Papel): String = when (p.media) {
    "na_index-4x6_4x6in" -> "Foto padrão"
    "na_5x7_5x7in" -> "Foto maior"
    "iso_a6_105x148mm" -> "Cartão postal"
    "iso_a5_148x210mm" -> "Meia folha A4"
    "iso_a4_210x297mm" -> "Folha comum, 21 x 29,7 cm"
    "na_letter_8.5x11in" -> "Tamanho carta, 21,6 x 27,9 cm"
    else -> ""
}

// ---------------------------------------------------------------
// Foto: escolher o papel
// ---------------------------------------------------------------
class PaginaPapel(a: MainActivity) : Pagina(a) {
    override val titulo: String get() = "Tamanho do papel"
    override val passo: String get() = "Passo 1 de 4"

    override fun criar(): View {
        val t = a.sessao.trabalho
        val col = Ui.coluna(a)
        col.addView(Ui.texto(a, "Em qual papel você vai imprimir esta foto?"))
        for (p in Catalogo.papeis) {
            col.addView(Ui.itemLista(a, p.nome, descricaoPapel(p)) {
                t.papel = p
                t.ox = 0.5f
                t.oy = 0.5f
                a.ir(PaginaEditor(a))
            })
        }
        return col
    }
}

// ---------------------------------------------------------------
// Quadro: escolher o tamanho
// ---------------------------------------------------------------
class PaginaTamanhoQuadro(a: MainActivity) : Pagina(a) {
    override val titulo: String get() = "Tamanho do quadro"
    override val passo: String get() = "Passo 1 de 4"

    override fun criar(): View {
        val t = a.sessao.trabalho
        val col = Ui.coluna(a)
        col.addView(Ui.texto(a, "Qual o tamanho do quadro (da foto, sem a moldura)?"))
        val gMarcas = Ui.grupo(a)
        gMarcas.addView(
            Ui.chave(a, "Marcas de corte nos cantos", t.marcas) { t.marcas = it }
        )
        col.addView(gMarcas)
        col.addView(
            Ui.texto(
                a,
                "Os tamanhos 10x15, 13x18 e A4 saem direto no papel. " +
                    "Os outros saem numa folha A4, no tamanho certo, para você cortar.",
                14f
            )
        )
        for (q in Catalogo.quadros) {
            val sub = if (q.papelDireto != null) {
                "Sai direto no papel"
            } else {
                "Sai numa folha A4, para você cortar"
            }
            col.addView(Ui.itemLista(a, q.nome, sub) {
                t.quadro = q
                t.ox = 0.5f
                t.oy = 0.5f
                a.ir(PaginaEditor(a))
            })
        }
        return col
    }
}

// ---------------------------------------------------------------
// Editor de foto
// ---------------------------------------------------------------
class PaginaEditor(a: MainActivity) : Pagina(a) {
    override val titulo: String get() = "Ajustar a foto"
    override val passo: String get() = "Passo 2 de 4"

    private var previa: ImageView? = null

    private fun atualizarPrevia() {
        val t = a.sessao.trabalho
        val m = t.miniatura ?: return
        previa?.setImageBitmap(Imagem.renderizar(m, t.ajustes, t.razao(), t.ox, t.oy, 900))
    }

    override fun criar(): View {
        val t = a.sessao.trabalho
        val aj = t.ajustes
        val col = Ui.coluna(a)

        val img = ImageView(a)
        img.scaleType = ImageView.ScaleType.FIT_CENTER
        img.background = Ui.arredondado(a, Ui.CARTAO_SUAVE, 16f)
        img.contentDescription = "Prévia da foto"
        img.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            Ui.dp(a, 340)
        )
        previa = img
        col.addView(img)
        atualizarPrevia()

        val ferramentas = Ui.linha(a)
        ferramentas.addView(Ui.botaoPequeno(a, "Girar", true) {
            aj.giro = (aj.giro + 1) % 4
            a.mostrarTopo()
        })
        ferramentas.addView(Ui.botaoPequeno(a, "Espelhar", true) {
            aj.espelho = !aj.espelho
            a.mostrarTopo()
        })
        ferramentas.addView(
            Ui.botaoPequeno(a, if (t.deitado) "Folha: deitada" else "Folha: em pé", true) {
                t.deitado = !t.deitado
                t.ox = 0.5f
                t.oy = 0.5f
                a.mostrarTopo()
            }
        )
        col.addView(ferramentas)

        col.addView(Ui.secao(a, "Estilos"))
        val rolagem = HorizontalScrollView(a)
        val fila = Ui.linha(a)
        for (e in Catalogo.estilos) {
            fila.addView(Ui.botaoPequeno(a, e.nome, false) {
                aj.brilho = e.brilho
                aj.contraste = e.contraste
                aj.saturacao = e.saturacao
                aj.temperatura = e.temperatura
                a.mostrarTopo()
            })
        }
        rolagem.addView(fila)
        col.addView(rolagem)

        col.addView(Ui.secao(a, "Cor e luz"))
        val gCor = Ui.grupo(a)
        gCor.addView(Ui.deslizante(a, "Brilho", -100, 100, aj.brilho) {
            aj.brilho = it
            atualizarPrevia()
        })
        gCor.addView(Ui.deslizante(a, "Contraste", -100, 100, aj.contraste) {
            aj.contraste = it
            atualizarPrevia()
        })
        gCor.addView(Ui.deslizante(a, "Saturação (força da cor)", -100, 100, aj.saturacao) {
            aj.saturacao = it
            atualizarPrevia()
        })
        gCor.addView(Ui.deslizante(a, "Temperatura (frio ... quente)", -100, 100, aj.temperatura) {
            aj.temperatura = it
            atualizarPrevia()
        })

        col.addView(gCor)

        col.addView(Ui.secao(a, "Enquadramento"))
        col.addView(
            Ui.texto(a, "Se a foto não tem o mesmo formato do papel, uma parte é cortada. Escolha qual parte fica.", 14f)
        )
        val gEnq = Ui.grupo(a)
        gEnq.addView(Ui.deslizante(a, "Mover para os lados", 0, 100, (t.ox * 100).toInt()) {
            t.ox = it / 100f
            atualizarPrevia()
        })
        gEnq.addView(Ui.deslizante(a, "Mover para cima ou para baixo", 0, 100, (t.oy * 100).toInt()) {
            t.oy = it / 100f
            atualizarPrevia()
        })

        col.addView(gEnq)
        col.addView(Ui.espaco(a, 8))
        col.addView(Ui.botaoSecundario(a, "Zerar cores") {
            aj.zerarCores()
            a.mostrarTopo()
        })
        col.addView(Ui.botaoGrande(a, "Continuar") { a.ir(PaginaOpcoes(a)) })
        return col
    }
}

// ---------------------------------------------------------------
// Opções de impressão (foto, quadro e documento)
// ---------------------------------------------------------------
class PaginaOpcoes(a: MainActivity) : Pagina(a) {
    override val titulo: String get() = "Opções de impressão"
    override val passo: String
        get() = if (a.sessao.trabalho.modo == "doc") "Passo 1 de 2" else "Passo 3 de 4"

    override fun criar(): View {
        val s = a.sessao
        val t = s.trabalho
        val col = Ui.coluna(a)

        var campoDe: EditText? = null
        var campoAte: EditText? = null

        if (t.modo == "doc") {
            col.addView(Ui.texto(a, "Arquivo: ${t.docNome} (${t.docPaginas} página(s))"))
            val papeis = Catalogo.papeisDocumento
            col.addView(
                Ui.seletor(a, "Tamanho do papel", papeis, papeis.indexOf(t.papel).coerceAtLeast(0)) {
                    t.papel = it
                }
            )
            if (t.docPdf && t.docPaginas > 1) {
                col.addView(Ui.secao(a, "Quais páginas?"))
                val linha = Ui.linha(a)
                val de = Ui.campo(a, "De")
                de.inputType = InputType.TYPE_CLASS_NUMBER
                de.setText(t.de.toString())
                de.hint = "De"
                val ate = Ui.campo(a, "Até")
                ate.inputType = InputType.TYPE_CLASS_NUMBER
                ate.setText(t.ate.toString())
                ate.hint = "Até"
                linha.addView(de, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                linha.addView(
                    Ui.texto(a, "  até  "),
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
                linha.addView(ate, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                col.addView(linha)
                campoDe = de
                campoAte = ate
            }
        } else {
            col.addView(Ui.texto(a, "${t.descricao()} - folha ${t.papelDaFolha().nome}"))
        }

        val gOpc = Ui.grupo(a)
        val tipos = s.tipos
        val indiceTipo = tipos.indexOfFirst { it.chave == t.tipo?.chave }.coerceAtLeast(0)
        gOpc.addView(Ui.seletor(a, "Tipo de papel", tipos, indiceTipo) { t.tipo = it })

        val qualidades = Catalogo.qualidades
        val indiceQualidade = qualidades.indexOfFirst { it.valor == t.qualidade }.coerceAtLeast(0)
        gOpc.addView(Ui.seletor(a, "Qualidade", qualidades, indiceQualidade) { t.qualidade = it.valor })

        val cores = listOf("Colorido", "Preto e branco")
        gOpc.addView(
            Ui.seletor(a, "Cor", cores, if (t.colorido) 0 else 1) { t.colorido = (it == "Colorido") }
        )

        if (t.modo != "doc" && !t.usaFolhaComMarcas()) {
            gOpc.addView(Ui.chave(a, "Sem borda (encher a folha)", t.semBorda) { t.semBorda = it })
        }

        gOpc.addView(Ui.espaco(a, 8))
        gOpc.addView(Ui.contador(a, "Cópias", t.copias, 1, 99) { t.copias = it })
        col.addView(gOpc)
        col.addView(Ui.espaco(a, 12))

        col.addView(Ui.botaoGrande(a, "Continuar") {
            if (t.modo == "doc") {
                val de = campoDe?.text?.toString()?.toIntOrNull() ?: 1
                val ate = campoAte?.text?.toString()?.toIntOrNull() ?: t.docPaginas
                t.de = de.coerceIn(1, t.docPaginas)
                t.ate = ate.coerceIn(t.de, t.docPaginas)
            }
            a.ir(PaginaImprimir(a))
        })
        return col
    }
}

// ---------------------------------------------------------------
// Imprimir
// ---------------------------------------------------------------
class PaginaImprimir(a: MainActivity) : Pagina(a) {
    override val titulo: String get() = "Imprimir"
    override val passo: String
        get() = if (a.sessao.trabalho.modo == "doc") "Passo 2 de 2" else "Passo 4 de 4"

    override fun criar(): View {
        val s = a.sessao
        val t = s.trabalho
        val col = Ui.coluna(a)

        col.addView(Ui.secao(a, "Resumo"))
        val resumo = Ui.grupo(a)
        resumo.addView(Ui.texto(a, t.descricao()))
        resumo.addView(Ui.texto(a, "Papel: ${t.papelDaFolha().nome} - ${t.tipo?.nome ?: "Automático"}"))
        resumo.addView(
            Ui.texto(
                a,
                "Qualidade: ${Catalogo.qualidades.firstOrNull { it.valor == t.qualidade }?.nome ?: ""}" +
                    " - ${if (t.colorido) "Colorido" else "Preto e branco"}"
            )
        )
        if (t.modo != "doc" && !t.usaFolhaComMarcas()) {
            resumo.addView(Ui.texto(a, if (t.semBorda) "Sem borda" else "Com borda"))
        }
        if (t.modo == "doc") {
            resumo.addView(Ui.texto(a, "Páginas ${t.de} a ${t.ate}"))
        }
        resumo.addView(Ui.texto(a, "Cópias: ${t.copias}"))

        col.addView(resumo)

        val resultado = Ui.texto(a, "", 16f)

        if (!s.conectada) {
            col.addView(Ui.secao(a, "A impressora não está conectada"))
            col.addView(Ui.botaoGrande(a, "Conectar impressora") { a.ir(PaginaImpressora(a)) })
            return col
        }

        val botao = Ui.botaoGrande(a, "Imprimir agora") {}
        botao.setOnClickListener {
            botao.isEnabled = false
            resultado.text = "Enviando para a impressora..."
            iniciar(resultado, botao)
        }
        col.addView(botao)
        col.addView(resultado)
        col.addView(Ui.botaoSecundario(a, "Voltar ao início") { a.inicio() })
        return col
    }

    private fun iniciar(resultado: TextView, botao: View) {
        val s = a.sessao
        val t = s.trabalho
        Thread {
            var erro: String? = null
            try {
                val papel = t.papelDaFolha()
                val ehDoc = t.modo == "doc"
                val opc = OpcoesImpressao(
                    nomeMedia = papel.media,
                    larguraCentMm = papel.largura,
                    alturaCentMm = papel.altura,
                    tipoPapel = t.tipo?.chave,
                    qualidade = t.qualidade,
                    colorido = t.colorido,
                    semBorda = !ehDoc && t.semBorda && !t.usaFolhaComMarcas(),
                    copias = if (ehDoc) 1 else t.copias,
                    conteudo = if (ehDoc) "auto" else "photo"
                )

                if (!ehDoc) {
                    val fonte = t.fonte ?: throw IllegalStateException("sem foto")
                    val recortada = Imagem.renderizar(fonte, t.ajustes, t.razao(), t.ox, t.oy, 4000)
                    val pronta: Bitmap = if (t.usaFolhaComMarcas()) {
                        val folha = Catalogo.a4
                        val fl = if (t.deitado) folha.alturaCm else folha.larguraCm
                        val fa = if (t.deitado) folha.larguraCm else folha.alturaCm
                        Imagem.montarFolha(recortada, t.larguraFinalCm(), t.alturaFinalCm(), fl, fa, t.marcas)
                    } else {
                        recortada
                    }
                    val r = Impressao.enviar(s, pronta, opc)
                    if (!r.deuCerto) {
                        erro = "A impressora recusou (código ${r.status}). ${r.texto("status-message") ?: ""}"
                    }
                } else {
                    erro = imprimirDocumento(t, opc, resultado)
                }
            } catch (e: CertificadoMudouException) {
                erro = "O certificado da impressora mudou. Em Configurações, toque em " +
                    "Esquecer impressora e conecte de novo."
            } catch (e: Exception) {
                erro = "Não consegui enviar. Confira o Wi-Fi e tente de novo."
            } catch (e: OutOfMemoryError) {
                erro = "O celular ficou sem memória. Tente uma foto menor."
            }

            val falha = erro
            a.runOnUiThread {
                botao.isEnabled = true
                if (falha == null) {
                    resultado.text = "Pronto! Foi enviado para a impressora."
                    Historico.adicionar(
                        a,
                        "${if (t.modo == "doc") "Documento" else t.descricao()} - ${t.papelDaFolha().nome}, ${if (t.colorido) "colorido" else "P&B"}, ${t.copias} cópia(s)"
                    )
                } else {
                    resultado.text = falha
                }
            }
        }.start()
    }

    // Manda cada página do documento, uma por vez. Devolve o erro, ou null se deu certo.
    private fun imprimirDocumento(t: Trabalho, opc: OpcoesImpressao, resultado: TextView): String? {
        val s = a.sessao
        val total = (t.ate - t.de + 1) * t.copias
        var feitas = 0
        val leitor: LeitorPdf? = if (t.docPdf) {
            val uri = t.docUri ?: return "Arquivo não encontrado."
            LeitorPdf(a.contentResolver, uri)
        } else {
            null
        }
        try {
            for (copia in 1..t.copias) {
                for (pagina in t.de..t.ate) {
                    feitas++
                    val numero = feitas
                    a.runOnUiThread { resultado.text = "Enviando página $numero de $total..." }
                    val imagem: Bitmap = if (leitor != null) {
                        leitor.pagina(pagina - 1, 200) ?: return "Não consegui ler a página $pagina."
                    } else {
                        t.fonte ?: return "Imagem não encontrada."
                    }
                    val r = Impressao.enviar(s, imagem, opc)
                    if (!r.deuCerto) {
                        return "A impressora recusou (código ${r.status}). ${r.texto("status-message") ?: ""}"
                    }
                }
            }
        } finally {
            leitor?.fechar()
        }
        return null
    }
}

// ---------------------------------------------------------------
// Impressora e tinta
// ---------------------------------------------------------------
class PaginaImpressora(a: MainActivity) : Pagina(a) {
    override val titulo: String get() = "Impressora e tinta"
    override val atualizavel: Boolean get() = true

    override fun criar(): View {
        val s = a.sessao
        val col = Ui.coluna(a)

        col.addView(Ui.texto(a, s.mensagem, 16f))

        val campo = Ui.campo(a, "Número da impressora na rede (IP)")
        campo.inputType = InputType.TYPE_CLASS_TEXT
        campo.setText(s.ip)
        col.addView(campo)

        val linha = Ui.linha(a)
        linha.addView(Ui.botaoPequeno(a, "Procurar", true) { a.rede.procurar() })
        linha.addView(Ui.botaoPequenoCheio(a, "Conectar", true) {
            val ip = campo.text.toString().trim()
            if (ip.isEmpty()) {
                a.avisar("Toque em Procurar ou digite o IP.")
            } else {
                a.rede.conectar(ip)
            }
        })
        col.addView(linha)

        if (s.conectada) {
            col.addView(Ui.secao(a, s.nomeImpressora))
            col.addView(Ui.texto(a, "Situação: ${s.situacao}"))

            col.addView(Ui.secao(a, "Tinta"))
            if (s.tintas.isEmpty()) {
                col.addView(Ui.texto(a, "A impressora não informou o nível de tinta."))
            } else {
                val gTinta = Ui.grupo(a)
                for (tinta in s.tintas) {
                    gTinta.addView(Ui.texto(a, "${tinta.nome}: ${tinta.nivel}%", 15f))
                    val barra = ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal)
                    barra.max = 100
                    barra.progress = tinta.nivel
                    barra.progressTintList = ColorStateList.valueOf(tinta.cor)
                    gTinta.addView(barra)
                }
                col.addView(gTinta)
            }

            col.addView(Ui.secao(a, "Teste"))
            col.addView(Ui.texto(a, "Imprime uma folha A4 com cores e linhas finas para ver se o jato está bom.", 14f))
            col.addView(Ui.botaoSecundario(a, "Imprimir página de teste") { a.imprimirTeste() })
        }

        col.addView(Ui.secao(a, "Aplicativo"))
        col.addView(Ui.texto(a, "Versão: ${s.versaoNome}"))
        col.addView(Ui.botao(a, "Procurar atualização") { a.procurarAtualizacao(true) })
        return col
    }
}

// ---------------------------------------------------------------
// Histórico
// ---------------------------------------------------------------
class PaginaHistorico(a: MainActivity) : Pagina(a) {
    override val titulo: String get() = "Histórico"

    override fun criar(): View {
        val col = Ui.coluna(a)
        val itens = Historico.listar(a)
        if (itens.isEmpty()) {
            col.addView(Ui.texto(a, "Ainda não há nada impresso.", 18f))
            col.addView(Ui.texto(a, "Quando você imprimir uma foto ou um documento, ele aparece aqui.", 14f))
        } else {
            for (i in itens) {
                val g = Ui.grupo(a)
                g.addView(Ui.texto(a, i, 15f))
                col.addView(g)
            }
            col.addView(Ui.espaco(a, 12))
            col.addView(Ui.botaoSecundario(a, "Limpar histórico") {
                Historico.limpar(a)
                a.mostrarTopo()
            })
        }
        return col
    }
}

// ---------------------------------------------------------------
// Configurações
// ---------------------------------------------------------------
class PaginaConfiguracoes(a: MainActivity) : Pagina(a) {
    override val titulo: String get() = "Configurações"
    override val atualizavel: Boolean get() = true

    override fun criar(): View {
        val s = a.sessao
        val col = Ui.coluna(a)

        col.addView(Ui.secao(a, "Impressão padrão"))
        col.addView(Ui.texto(a, "Valem sempre que você começa uma foto ou quadro novo.", 14f, Ui.SUBTEXTO))

        val g1 = Ui.grupo(a)
        val qualidades = Catalogo.qualidades
        val indiceQualidade = qualidades.indexOfFirst { it.valor == Config.qualidade(a) }.coerceAtLeast(0)
        g1.addView(Ui.seletor(a, "Qualidade", qualidades, indiceQualidade) {
            Config.definirQualidade(a, it.valor)
        })

        val cores = listOf("Colorido", "Preto e branco")
        g1.addView(Ui.seletor(a, "Cor", cores, if (Config.colorido(a)) 0 else 1) {
            Config.definirColorido(a, it == "Colorido")
        })

        g1.addView(Ui.chave(a, "Sem borda (encher a folha)", Config.semBorda(a)) {
            Config.definirSemBorda(a, it)
        })
        g1.addView(Ui.contador(a, "Cópias", Config.copias(a), 1, 99) {
            Config.definirCopias(a, it)
        })

        col.addView(g1)

        col.addView(Ui.secao(a, "Atualização do app"))

        val g2 = Ui.grupo(a)
        g2.addView(Ui.chave(a, "Avisar quando sair versão nova", Config.avisarAtualizacao(a)) {
            Config.definirAvisarAtualizacao(a, it)
        })
        g2.addView(Ui.texto(a, "Versão instalada: ${s.versaoNome}", 15f))
        val nova = s.atualizacao
        if (nova != null && nova.numero > s.versaoAtual) {
            g2.addView(Ui.texto(a, "Versão nova pronta: ${nova.nome}", 15f, Ui.PRIMARIA))
            g2.addView(Ui.botao(a, "Atualizar agora") { a.instalarAtualizacao(nova) })
        }
        g2.addView(Ui.botaoSecundario(a, "Procurar atualização") { a.procurarAtualizacao(true) })

        col.addView(g2)

        col.addView(Ui.secao(a, "Impressora"))

        val g3 = Ui.grupo(a)
        g3.addView(
            Ui.texto(
                a,
                if (s.ip.isEmpty()) "Nenhuma impressora salva." else "Impressora salva: ${s.ip}",
                15f
            )
        )
        g3.addView(Ui.botaoSecundario(a, "Procurar ou trocar impressora") { a.ir(PaginaImpressora(a)) })
        if (s.ip.isNotEmpty()) {
            g3.addView(Ui.botaoSecundario(a, "Esquecer impressora") { a.esquecerImpressora() })
        }

        col.addView(g3)

        col.addView(Ui.secao(a, "Dados"))

        val g4 = Ui.grupo(a)
        g4.addView(Ui.botaoSecundario(a, "Limpar histórico") {
            Historico.limpar(a)
            a.avisar("Histórico limpo.")
        })

        col.addView(g4)

        col.addView(Ui.secao(a, "Sobre"))

        val g5 = Ui.grupo(a)
        g5.addView(Ui.texto(a, "Print Studio ${s.versaoNome}", 15f))
        col.addView(g5)

        col.addView(Ui.espaco(a, 24))
        return col
    }
}
