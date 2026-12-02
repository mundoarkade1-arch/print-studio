package com.meuapp.printstudio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.print.PrintHelper
import com.google.android.material.switchmaterial.SwitchMaterial

class MainActivity : AppCompatActivity() {

    private var foto: Bitmap? = null

    private val escolherFoto =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) abrirFoto(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<Button>(R.id.botao_escolher).setOnClickListener {
            escolherFoto.launch("image/*")
        }

        findViewById<Button>(R.id.botao_imprimir).setOnClickListener {
            imprimir()
        }
    }

    private fun abrirFoto(uri: Uri) {
        val bitmap = lerFotoReduzida(uri, 3000)
        if (bitmap == null) {
            Toast.makeText(this, R.string.erro_foto, Toast.LENGTH_LONG).show()
            return
        }
        foto = bitmap
        findViewById<ImageView>(R.id.previa).setImageBitmap(bitmap)
        findViewById<TextView>(R.id.dica).setText(R.string.dica_foto)
    }

    // Lê a foto em tamanho menor para o celular não travar com fotos grandes.
    private fun lerFotoReduzida(uri: Uri, ladoMaximo: Int): Bitmap? {
        return try {
            val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, medidas)
            }
            var reducao = 1
            while (medidas.outWidth / reducao > ladoMaximo || medidas.outHeight / reducao > ladoMaximo) {
                reducao *= 2
            }
            val opcoes = BitmapFactory.Options().apply { inSampleSize = reducao }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opcoes)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun imprimir() {
        val bitmap = foto
        if (bitmap == null) {
            Toast.makeText(this, R.string.sem_foto, Toast.LENGTH_SHORT).show()
            return
        }
        val semBorda = findViewById<SwitchMaterial>(R.id.chave_sem_borda).isChecked
        val ajudante = PrintHelper(this)
        ajudante.scaleMode =
            if (semBorda) PrintHelper.SCALE_MODE_FILL else PrintHelper.SCALE_MODE_FIT
        ajudante.colorMode = PrintHelper.COLOR_MODE_COLOR
        ajudante.printBitmap("Print Studio - foto", bitmap)
    }
}
