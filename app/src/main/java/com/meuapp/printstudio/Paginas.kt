package com.meuapp.printstudio

import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.text.InputType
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
    abstract fun criar(): View
}

// ---------------------------------------------------------------
// Início
// ---------------------------------------------------------------
class PaginaInicio(a: MainActivity) : Pagina(a) {
    override val titulo: String get() = "Print Studio"
    override val atualizavel: Boolean get() = true

    override fun criar(): View {
        val s = a.sessao
        val col = Ui.coluna(a)

        val status = if (s.conectada) {
            "Impressora: ${s.nomeImpressora} (${s.situacao})"
        } else {
            "Impressora não conectada"
        }
        col.addView(Ui.texto(a, status, 16f))

        val nova = s.atualizacao
        if (nova != null && nova.numero > s.versaoAtual) {
            col.addView(Ui.secao(a, "Tem versão nova do app: ${nova.nome}"))
            col.addView(Ui.botao(a, "Baixar no GitHub") { a.abrirLink(nova.link) })
        }

        col.addView(Ui.espaco(a, 12))
        col.addView(Ui.botaoGrande(a, "Imprimir foto") { a.comecarFoto() })
        col.addView(Ui.botaoGrande(a, "Fazer quadro") { a.comecarQuadro() })
        col.addView(Ui.botaoGrande(a, "Documentos e outros") { a.comecarDocumento() })
        col.addView(Ui.botaoGrande(a, "Impressora e tinta") { a.ir(PaginaImpressora(a)) })
        col.addView(Ui.botaoGrande(a, "Histórico") { a.ir(PaginaHistorico(a)) })
        return col
    }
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
            col.addView(Ui.botaoGrande(a, p.nome) {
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
        col.addView(
            Ui.chave(a, "Marcas de corte nos cantos", t.marcas) { t.marcas = it }
        )
        col.addView(
            Ui.texto(
                a,
                "Os tamanhos 10x15, 13x18 e A4 saem direto no papel. " +
                    "Os outros saem numa folha A4, no tamanho certo, para você cortar.",
                14f
            )
        )
        for (q in Catalogo.quadros) {
            col.addView(Ui.botaoGrande(a, q.nome) {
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
        col.addView(Ui.deslizante(a, "Brilho", -100, 100, aj.brilho) {
            aj.brilho = it
            atualizarPrevia()
        })
        col.addView(Ui.deslizante(a, "Contraste", -100, 100, aj.contraste) {
            aj.contraste = it
            atualizarPrevia()
        })
        col.addView(Ui.deslizante(a, "Saturação (força da cor)", -100, 100, aj.saturacao) {
            aj.saturacao = it
            atualizarPrevia()
        })
        col.addView(Ui.deslizante(a, "Temperatura (frio ... quente)", -100, 100, aj.temperatura) {
            aj.temperatura = it
            atualizarPrevia()
        })

        col.addView(Ui.secao(a, "Enquadramento"))
        col.addView(
            Ui.texto(a, "Se a foto não tem o mesmo formato do papel, uma parte é cortada. Escolha qual parte fica.", 14f)
        )
        col.addView(Ui.deslizante(a, "Mover para os lados", 0, 100, (t.ox * 100).toInt()) {
            t.ox = it / 100f
            atualizarPrevia()
        })
        col.addView(Ui.deslizante(a, "Mover para cima ou para baixo", 0, 100, (t.oy * 100).toInt()) {
            t.oy = it / 100f
            atualizarPrevia()
        })

        col.addView(Ui.botao(a, "Zerar cores") {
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
                val de = EditText(a)
                de.inputType = InputType.TYPE_CLASS_NUMBER
                de.setText(t.de.toString())
                de.hint = "De"
                val ate = EditText(a)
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

        val tipos = s.tipos
        val indiceTipo = tipos.indexOfFirst { it.chave == t.tipo?.chave }.coerceAtLeast(0)
        col.addView(Ui.seletor(a, "Tipo de papel", tipos, indiceTipo) { t.tipo = it })

        val qualidades = Catalogo.qualidades
        val indiceQualidade = qualidades.indexOfFirst { it.valor == t.qualidade }.coerceAtLeast(0)
        col.addView(Ui.seletor(a, "Qualidade", qualidades, indiceQualidade) { t.qualidade = it.valor })

        val cores = listOf("Colorido", "Preto e branco")
        col.addView(
            Ui.seletor(a, "Cor", cores, if (t.colorido) 0 else 1) { t.colorido = (it == "Colorido") }
        )

        if (t.modo != "doc" && !t.usaFolhaComMarcas()) {
            col.addView(Ui.chave(a, "Sem borda (encher a folha)", t.semBorda) { t.semBorda = it })
        }

        col.addView(Ui.espaco(a, 8))
        col.addView(Ui.contador(a, "Cópias", t.copias, 1, 99) { t.copias = it })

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
        col.addView(Ui.texto(a, t.descricao()))
        col.addView(Ui.texto(a, "Papel: ${t.papelDaFolha().nome} - ${t.tipo?.nome ?: "Automático"}"))
        col.addView(
            Ui.texto(
                a,
                "Qualidade: ${Catalogo.qualidades.firstOrNull { it.valor == t.qualidade }?.nome ?: ""}" +
                    " - ${if (t.colorido) "Colorido" else "Preto e branco"}"
            )
        )
        if (t.modo != "doc" && !t.usaFolhaComMarcas()) {
            col.addView(Ui.texto(a, if (t.semBorda) "Sem borda" else "Com borda"))
        }
        if (t.modo == "doc") {
            col.addView(Ui.texto(a, "Páginas ${t.de} a ${t.ate}"))
        }
        col.addView(Ui.texto(a, "Cópias: ${t.copias}"))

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
        col.addView(Ui.botao(a, "Voltar ao início") { a.inicio() })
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
                        "${t.descricao()} - ${t.papelDaFolha().nome}, ${if (t.colorido) "colorido" else "P&B"}, ${t.copias} cópia(s)"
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

        val campo = EditText(a)
        campo.hint = "Número da impressora na rede (IP)"
        campo.inputType = InputType.TYPE_CLASS_TEXT
        campo.setText(s.ip)
        col.addView(campo)

        val linha = Ui.linha(a)
        linha.addView(Ui.botaoPequeno(a, "Procurar", true) { a.rede.procurar() })
        linha.addView(Ui.botaoPequeno(a, "Conectar", true) {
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
                for (tinta in s.tintas) {
                    col.addView(Ui.texto(a, "${tinta.nome}: ${tinta.nivel}%", 15f))
                    val barra = ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal)
                    barra.max = 100
                    barra.progress = tinta.nivel
                    barra.progressTintList = ColorStateList.valueOf(tinta.cor)
                    col.addView(barra)
                }
            }

            col.addView(Ui.secao(a, "Teste"))
            col.addView(Ui.texto(a, "Imprime uma folha A4 com cores e linhas finas para ver se o jato está bom.", 14f))
            col.addView(Ui.botao(a, "Imprimir página de teste") { a.imprimirTeste() })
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
            col.addView(Ui.texto(a, "Ainda não há nada impresso."))
        } else {
            for (i in itens) {
                col.addView(Ui.texto(a, i, 15f))
            }
            col.addView(Ui.botao(a, "Limpar histórico") {
                Historico.limpar(a)
                a.mostrarTopo()
            })
        }
        return col
    }
}
