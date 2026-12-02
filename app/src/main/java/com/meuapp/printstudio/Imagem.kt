package com.meuapp.printstudio

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.ByteArrayOutputStream
import kotlin.math.max

object Imagem {

    // Junta brilho, contraste, saturação e temperatura num filtro só.
    fun filtro(a: Ajustes): ColorMatrixColorFilter {
        val saturacao = ColorMatrix()
        saturacao.setSaturation((1f + a.saturacao / 100f).coerceIn(0f, 2f))

        val t = a.temperatura / 100f
        val temperatura = ColorMatrix(
            floatArrayOf(
                1f + 0.25f * t, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f - 0.25f * t, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )

        val c = (1f + a.contraste / 100f).coerceIn(0f, 2f)
        val desloc = (1f - c) * 128f + a.brilho * 1.5f
        val contraste = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, desloc,
                0f, c, 0f, 0f, desloc,
                0f, 0f, c, 0f, desloc,
                0f, 0f, 0f, 1f, 0f
            )
        )

        val total = ColorMatrix()
        total.postConcat(saturacao)
        total.postConcat(temperatura)
        total.postConcat(contraste)
        return ColorMatrixColorFilter(total)
    }

    // Lê a foto em tamanho menor e já endireita (rotação da câmera).
    fun lerReduzida(cr: ContentResolver, uri: Uri, ladoMax: Int): Bitmap? {
        return try {
            val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, medidas) }
            if (medidas.outWidth <= 0 || medidas.outHeight <= 0) return null
            var reducao = 1
            while (medidas.outWidth / reducao > ladoMax || medidas.outHeight / reducao > ladoMax) {
                reducao *= 2
            }
            val opcoes = BitmapFactory.Options().apply { inSampleSize = reducao }
            val bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opcoes) }
                ?: return null
            val orientacao = try {
                cr.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (e: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }
            corrigir(bmp, orientacao)
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }
    }

    private fun corrigir(b: Bitmap, orientacao: Int): Bitmap {
        val m = Matrix()
        when (orientacao) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            else -> return b
        }
        return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
    }

    fun reduzir(b: Bitmap, ladoMax: Int): Bitmap {
        val maior = max(b.width, b.height)
        if (maior <= ladoMax) return b
        val e = ladoMax.toFloat() / maior
        val w = (b.width * e).toInt().coerceAtLeast(1)
        val h = (b.height * e).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(b, w, h, true)
    }

    // Gira/espelha, corta no formato do papel (razao = largura/altura),
    // aplica as cores e entrega no tamanho pedido.
    fun renderizar(
        origem: Bitmap,
        a: Ajustes,
        razao: Float?,
        ox: Float,
        oy: Float,
        ladoMax: Int
    ): Bitmap {
        var base = origem
        if (a.giro != 0 || a.espelho) {
            val m = Matrix()
            if (a.espelho) m.postScale(-1f, 1f)
            m.postRotate(a.giro * 90f)
            base = Bitmap.createBitmap(origem, 0, 0, origem.width, origem.height, m, true)
        }

        var cx = 0
        var cy = 0
        var cw = base.width
        var ch = base.height
        if (razao != null && razao > 0f) {
            val atual = base.width.toFloat() / base.height
            if (atual > razao) {
                cw = (base.height * razao).toInt().coerceIn(1, base.width)
                cx = ((base.width - cw) * ox.coerceIn(0f, 1f)).toInt()
            } else {
                ch = (base.width / razao).toInt().coerceIn(1, base.height)
                cy = ((base.height - ch) * oy.coerceIn(0f, 1f)).toInt()
            }
        }

        val maior = max(cw, ch)
        val escala = if (maior > ladoMax) ladoMax.toFloat() / maior else 1f
        val sw = (cw * escala).toInt().coerceAtLeast(1)
        val sh = (ch * escala).toInt().coerceAtLeast(1)

        val saida = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(saida)
        val tinta = Paint(Paint.FILTER_BITMAP_FLAG)
        tinta.colorFilter = filtro(a)
        canvas.drawBitmap(base, Rect(cx, cy, cx + cw, cy + ch), Rect(0, 0, sw, sh), tinta)
        return saida
    }

    // Coloca a foto no tamanho exato do quadro, no meio da folha,
    // com marquinhas de corte nos cantos (a 300 pontos por polegada).
    fun montarFolha(
        foto: Bitmap,
        quadroLcm: Float,
        quadroAcm: Float,
        folhaLcm: Float,
        folhaAcm: Float,
        marcas: Boolean
    ): Bitmap {
        val px = 300f / 2.54f
        val fw = (folhaLcm * px).toInt()
        val fh = (folhaAcm * px).toInt()
        val saida = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(saida)
        canvas.drawColor(Color.WHITE)

        val qw = quadroLcm * px
        val qh = quadroAcm * px
        val esq = (fw - qw) / 2f
        val topo = (fh - qh) / 2f
        val dir = esq + qw
        val base = topo + qh

        val tinta = Paint(Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(foto, null, RectF(esq, topo, dir, base), tinta)

        if (marcas) {
            val linha = Paint()
            linha.color = Color.BLACK
            linha.strokeWidth = 3f
            val folga = 0.1f * px
            val tamanho = 0.35f * px
            val xs = floatArrayOf(esq, dir)
            val ys = floatArrayOf(topo, base)
            for (xi in 0..1) {
                for (yi in 0..1) {
                    val x = xs[xi]
                    val y = ys[yi]
                    val dx = if (xi == 0) -1f else 1f
                    val dy = if (yi == 0) -1f else 1f
                    canvas.drawLine(x + dx * folga, y, x + dx * (folga + tamanho), y, linha)
                    canvas.drawLine(x, y + dy * folga, x, y + dy * (folga + tamanho), linha)
                }
            }
        }
        return saida
    }

    // Folha de teste: barras de cor, cinzas e linhas finas.
    fun paginaTeste(): Bitmap {
        val w = 2480
        val h = 3508
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(Color.WHITE)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.BLACK
        p.textSize = 90f
        c.drawText("Print Studio - pagina de teste", 200f, 300f, p)

        val cores = intArrayOf(
            Color.CYAN, Color.MAGENTA, Color.YELLOW, Color.BLACK,
            Color.RED, Color.GREEN, Color.BLUE
        )
        val larg = (w - 400) / cores.size.toFloat()
        for (i in cores.indices) {
            p.color = cores[i]
            c.drawRect(200f + i * larg, 500f, 200f + (i + 1) * larg, 1300f, p)
        }

        val largCinza = (w - 400) / 16f
        for (i in 0 until 16) {
            val g = i * 17
            p.color = Color.rgb(g, g, g)
            c.drawRect(200f + i * largCinza, 1500f, 200f + (i + 1) * largCinza, 2100f, p)
        }

        p.color = Color.BLACK
        p.strokeWidth = 2f
        for (i in 0 until 40) {
            val y = 2300f + i * 20f
            c.drawLine(200f, y, w - 200f, y, p)
        }
        return b
    }

    fun contarPaginas(cr: ContentResolver, uri: Uri): Int {
        return try {
            val leitor = LeitorPdf(cr, uri)
            val n = leitor.total
            leitor.fechar()
            n
        } catch (e: Exception) {
            0
        }
    }
}

// Abre um PDF e desenha cada página como imagem.
class LeitorPdf(cr: ContentResolver, uri: Uri) {
    private val fd: ParcelFileDescriptor? = cr.openFileDescriptor(uri, "r")
    private val pdf: PdfRenderer? = if (fd != null) PdfRenderer(fd) else null

    val total: Int get() = pdf?.pageCount ?: 0

    fun pagina(indice: Int, dpi: Int): Bitmap? {
        val leitor = pdf ?: return null
        val pag = leitor.openPage(indice)
        try {
            var w = (pag.width * dpi / 72f).toInt().coerceAtLeast(1)
            var h = (pag.height * dpi / 72f).toInt().coerceAtLeast(1)
            val maior = max(w, h)
            if (maior > 3600) {
                val e = 3600f / maior
                w = (w * e).toInt().coerceAtLeast(1)
                h = (h * e).toInt().coerceAtLeast(1)
            }
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.WHITE)
            pag.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
            return bmp
        } finally {
            pag.close()
        }
    }

    fun fechar() {
        try {
            pdf?.close()
        } catch (e: Exception) {
        }
        try {
            fd?.close()
        } catch (e: Exception) {
        }
    }
}

object Impressao {
    // Gira para "em pé" se preciso, vira JPEG e manda para a impressora.
    fun enviar(s: Sessao, imagem: Bitmap, o: OpcoesImpressao): IppResposta {
        var b = imagem
        if (b.width > b.height) {
            val m = Matrix()
            m.postRotate(90f)
            b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
        }
        val saida = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.JPEG, 95, saida)
        return IppCliente.imprimir(s.ip, s.porta, s.caminho, saida.toByteArray(), o)
    }
}
