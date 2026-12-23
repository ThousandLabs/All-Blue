package com.thousandlabs.allblue.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import android.view.View
import java.io.File
import java.util.zip.ZipFile

/** Petits aperçus de la première page des documents, gardés dans le cache du téléphone. */
object Vignettes {
    private const val LARGEUR = 320
    private val memoire = object : LruCache<String, Bitmap>(12 * 1024 * 1024) { override fun sizeOf(k: String, v: Bitmap) = v.byteCount }
    private val absentes = java.util.Collections.synchronizedSet(HashSet<String>())

    private fun cle(f: File) = Integer.toHexString("${f.absolutePath}|${f.length()}|${f.lastModified()}".hashCode()) + "_" + f.length()
    private fun dossier(c: Context) = File(c.cacheDir, "vignettes").apply { mkdirs() }

    fun enMemoire(f: File): Bitmap? = memoire.get(f.absolutePath + f.lastModified())

    /** À appeler hors du fil principal. */
    fun charger(context: Context, f: File): Bitmap? {
        val m = f.absolutePath + f.lastModified()
        memoire.get(m)?.let { return it }
        val disque = File(dossier(context), cle(f))
        if (disque.exists()) BitmapFactory.decodeFile(disque.path)?.let { memoire.put(m, it); return it }
        if (m in absentes) return null
        val b = runCatching {
            when (typeOf(f.name)) {
                DocType.PDF -> pdf(f)
                DocType.IMAGE -> image(f)
                DocType.WORD, DocType.EXCEL, DocType.POWERPOINT -> ZipFile(f).use { z ->
                    z.getEntry("docProps/thumbnail.jpeg")?.let { e -> BitmapFactory.decodeStream(z.getInputStream(e)) }
                }
                else -> null
            }
        }.getOrNull()
        if (b == null) { absentes += m; return null }
        garder(context, f, b)
        return b
    }

    private fun garder(context: Context, f: File, b: Bitmap) {
        memoire.put(f.absolutePath + f.lastModified(), b)
        absentes -= f.absolutePath + f.lastModified()
        runCatching {
            File(dossier(context), cle(f)).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            dossier(context).listFiles()?.takeIf { it.size > 400 }?.sortedBy { it.lastModified() }?.take(100)?.forEach { it.delete() }
        }
    }

    private fun pdf(f: File): Bitmap? = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
        PdfRenderer(fd).use { r ->
            r.openPage(0).use { p ->
                val h = (LARGEUR.toLong() * p.height / p.width.coerceAtLeast(1)).toInt().coerceIn(40, 900)
                Bitmap.createBitmap(LARGEUR, h, Bitmap.Config.ARGB_8888).also { it.eraseColor(Color.WHITE); p.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }
            }
        }
    }

    private fun image(f: File): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = (o.outWidth / LARGEUR).coerceAtLeast(1) })
    }

    /** Photographie l'affichage d'un Word, Excel ou PowerPoint pour servir d'aperçu. */
    fun capturer(vue: View, f: File) {
        if (vue.width < 10 || !vue.isAttachedToWindow || f.absolutePath.contains("/cache/")) return
        runCatching {
            val e = LARGEUR.toFloat() / vue.width
            val b = Bitmap.createBitmap(LARGEUR, (LARGEUR * 1.25f).toInt().coerceAtMost((vue.height * e).toInt().coerceAtLeast(1)), Bitmap.Config.ARGB_8888)
            Canvas(b).apply { scale(e, e); translate(-vue.scrollX.toFloat(), -vue.scrollY.toFloat()) }.also { vue.draw(it) }
            val c = vue.context.applicationContext
            Thread { garder(c, f, b) }.start()
        }
    }
}
