package com.thousandlabs.allblue.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

/** Point en coordonnées relatives à la page affichée : (0,0) en haut à gauche, (1,1) en bas à droite. */
data class P(val x: Float, val y: Float)

sealed interface Mark
/** Trait de stylo ou de surligneur. [width] est relatif à la largeur de la page. */
data class StrokeMark(val points: List<P>, val color: Int, val width: Float, val highlighter: Boolean) : Mark
/** Texte posé sur la page ; [pos] est le coin haut-gauche, [size] relatif à la largeur de la page. */
data class TextMark(val pos: P, val text: String, val size: Float, val color: Int) : Mark
/** Image (signature) ; [pos] coin haut-gauche, [w] largeur relative, [ratio] hauteur / largeur de l'image. */
data class ImageMark(val pos: P, val w: Float, val ratio: Float, val bitmap: Bitmap) : Mark
/** Rectangle opaque : masquage définitif d'une information. */
data class BoxMark(val a: P, val b: P, val color: Int) : Mark

/** Entrée du sommaire. */
data class OutlineEntry(val title: String, val page: Int, val depth: Int)

/** Forme : rectangle, ellipse, trait ou flèche, de [a] à [b]. */
data class ShapeMark(val kind: Shape, val a: P, val b: P, val color: Int, val width: Float) : Mark
enum class Shape(val label: String) { RECT("Rectangle"), OVAL("Ellipse"), LINE("Trait"), ARROW("Flèche") }
/** Correction d'une ligne existante : l'ancien texte est recouvert avec la couleur du fond, le nouveau est écrit à sa place. */
data class FixMark(val line: TextLine, val text: String, val color: Int, val background: Int) : Mark

/** Une ligne de texte d'une page, positions entre 0 et 1. [xs] : bord gauche de chaque caractère, puis bord droit du dernier. */
data class TextLine(val text: String, val l: Float, val t: Float, val r: Float, val b: Float, val size: Float, val bold: Boolean, val serif: Boolean, val xs: FloatArray) {
    val baseline: Float get() = b
}

fun Mark.moved(dx: Float, dy: Float): Mark {
    fun P.m() = P(x + dx, y + dy)
    return when (this) {
        is StrokeMark -> copy(points = points.map { it.m() })
        is TextMark -> copy(pos = pos.m())
        is ImageMark -> copy(pos = pos.m())
        is BoxMark -> copy(a = a.m(), b = b.m())
        is ShapeMark -> copy(a = a.m(), b = b.m())
        is FixMark -> this
    }
}

/** Agrandit ou réduit une annotation autour de son coin haut gauche. */
fun Mark.scaled(f: Float): Mark = when (this) {
    is TextMark -> copy(size = (size * f).coerceIn(0.006f, 0.3f))
    is ImageMark -> copy(w = (w * f).coerceIn(0.03f, 1f))
    is BoxMark -> copy(b = P(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f))
    is ShapeMark -> copy(b = P(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f))
    else -> this
}

/** Cadre d'une annotation (gauche, haut, droite, bas) ; [ratio] = largeur / hauteur de la page. */
fun Mark.bounds(ratio: Float): FloatArray = when (this) {
    is StrokeMark -> floatArrayOf(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
    is TextMark -> { val n = text.split('\n'); floatArrayOf(pos.x, pos.y, pos.x + n.maxOf { it.length } * size * 0.52f, pos.y + n.size * size * 1.25f * ratio) }
    is ImageMark -> floatArrayOf(pos.x, pos.y, pos.x + w, pos.y + w * this.ratio * ratio)
    is BoxMark -> floatArrayOf(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y))
    is ShapeMark -> floatArrayOf(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y))
    is FixMark -> floatArrayOf(line.l, line.t, line.r, line.b)
}

/** Modifications et lecture du contenu des PDF (moteur PDFBox, licence Apache). */
object PdfTools {

    private fun load(file: File, password: String? = null): PDDocument =
        if (password == null) PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly())
        else PDDocument.load(file, password, MemoryUsageSetting.setupTempFileOnly())

    fun isEncrypted(file: File): Boolean = runCatching { load(file).use { it.isEncrypted } }
        .getOrElse { it is com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException }

    // ---------- Texte ----------

    /** Texte de chaque page (pour la recherche, le mode texte et la lecture à voix haute). */
    fun pagesText(file: File, onProgress: (Int, Int) -> Unit = { _, _ -> }): List<String> = load(file).use { doc ->
        val n = doc.numberOfPages
        val stripper = PDFTextStripper().apply { sortByPosition = true }
        List(n) { i ->
            stripper.startPage = i + 1
            stripper.endPage = i + 1
            onProgress(i + 1, n)
            runCatching { stripper.getText(doc) }.getOrDefault("")
        }
    }

    /** Lignes de texte d'une page avec leur place exacte (recherche surlignée, correction de texte). */
    fun lines(file: File, index: Int): List<TextLine> = runCatching {
        load(file).use { doc ->
            val out = ArrayList<TextLine>()
            val stripper = object : PDFTextStripper() {
                override fun writeString(text: String?, positions: MutableList<com.tom_roush.pdfbox.text.TextPosition>?) {
                    val p = positions?.filter { !it.unicode.isNullOrEmpty() } ?: return
                    if (p.isEmpty() || p.all { it.unicode.isBlank() }) return
                    val w = p[0].pageWidth; val h = p[0].pageHeight
                    if (w <= 0f || h <= 0f) return
                    val sb = StringBuilder(); val xs = ArrayList<Float>()
                    p.forEach { q -> q.unicode.forEachIndexed { k, c -> sb.append(c); xs.add((q.xDirAdj + q.widthDirAdj * k / q.unicode.length) / w) } }
                    val last = p.last(); val right = (last.xDirAdj + last.widthDirAdj) / w
                    xs.add(right)
                    val size = p.maxOf { it.fontSizeInPt }.takeIf { it > 1f } ?: p.maxOf { it.heightDir } * 1.4f
                    val base = p.maxOf { it.yDirAdj }
                    val font = runCatching { p[0].font?.name.orEmpty().lowercase() }.getOrDefault("")
                    out.add(TextLine(sb.toString(), p[0].xDirAdj / w, (base - size * 0.92f) / h, right, (base + size * 0.26f) / h, size / w,
                        "bold" in font || "black" in font || "heavy" in font,
                        listOf("times", "serif", "roman", "georgia", "garamond", "cambria", "caladea", "tinos").any { it in font } && "sans" !in font, xs.toFloatArray()))
                }
            }
            stripper.sortByPosition = true
            stripper.startPage = index + 1; stripper.endPage = index + 1
            stripper.getText(doc)
            out
        }
    }.getOrDefault(emptyList())

    fun outline(file: File): List<OutlineEntry> = runCatching {
        load(file).use { doc ->
            val out = ArrayList<OutlineEntry>()
            val root = doc.documentCatalog.documentOutline ?: return@use out
            fun walk(item: PDOutlineItem, depth: Int) {
                val page = runCatching { item.findDestinationPage(doc)?.let { doc.pages.indexOf(it) } }.getOrNull() ?: -1
                if (page >= 0) out.add(OutlineEntry(item.title ?: "Sans titre", page, depth))
                item.children().forEach { walk(it, depth + 1) }
                if (out.size > 2000) return
            }
            root.children().forEach { walk(it, 0) }
            out
        }
    }.getOrDefault(emptyList())

    // ---------- Pages ----------

    /**
     * Reconstruit le document : [order] liste les pages d'origine (index à partir de 0) dans le nouvel ordre,
     * avec une rotation supplémentaire en degrés. Les pages absentes sont supprimées.
     */
    fun rebuild(src: File, order: List<Pair<Int, Int>>, out: File) {
        load(src).use { doc ->
            val result = PDDocument()
            try {
                for ((index, extra) in order) {
                    val page = doc.getPage(index)
                    val imported = result.importPage(page)
                    imported.rotation = ((page.rotation + extra) % 360 + 360) % 360
                }
                result.save(out)
            } finally {
                result.close()
            }
        }
    }

    fun merge(files: List<File>, out: File) {
        val merger = PDFMergerUtility()
        files.forEach { merger.addSource(it) }
        merger.destinationFileName = out.absolutePath
        merger.mergeDocuments(MemoryUsageSetting.setupTempFileOnly())
    }

    // ---------- Mot de passe ----------

    fun removePassword(src: File, password: String, out: File) {
        load(src, password).use { doc ->
            doc.isAllSecurityToBeRemoved = true
            doc.save(out)
        }
    }

    fun addPassword(src: File, password: String, out: File) {
        load(src).use { doc ->
            val policy = StandardProtectionPolicy(password, password, AccessPermission())
            policy.encryptionKeyLength = 128
            doc.protect(policy)
            doc.save(out)
        }
    }

    // ---------- Numéros de page, filigrane, formulaires ----------

    /** Ajoute « n / total » en bas au centre de chaque page. */
    fun addPageNumbers(src: File, out: File) {
        load(src).use { doc ->
            val font = PDType1Font.HELVETICA
            val total = doc.numberOfPages
            doc.pages.forEachIndexed { i, page ->
                val box = page.cropBox
                val label = "${i + 1} / $total"
                val size = 10f
                val w = font.getStringWidth(label) / 1000f * size
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.beginText()
                    cs.setFont(font, size)
                    cs.setNonStrokingColor(0.25f, 0.25f, 0.25f)
                    cs.newLineAtOffset(box.lowerLeftX + (box.width - w) / 2f, box.lowerLeftY + 18f)
                    cs.showText(label)
                    cs.endText()
                }
            }
            doc.save(out)
        }
    }

    /** Filigrane en diagonale, gris et transparent, au centre de chaque page. */
    fun addWatermark(src: File, text: String, out: File) {
        load(src).use { doc ->
            val font = PDType1Font.HELVETICA_BOLD
            val label = encodable(font, text).ifBlank { "CONFIDENTIEL" }
            val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 0.16f }
            doc.pages.forEach { page ->
                val box = page.cropBox
                val diag = kotlin.math.sqrt(box.width * box.width + box.height * box.height)
                val unit = font.getStringWidth(label) / 1000f
                val size = (diag * 0.7f / unit.coerceAtLeast(0.1f)).coerceIn(18f, 120f)
                val w = unit * size
                val angle = kotlin.math.atan2(box.height, box.width)
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.setGraphicsStateParameters(gs)
                    cs.beginText()
                    cs.setFont(font, size)
                    cs.setNonStrokingColor(0.45f, 0.45f, 0.45f)
                    val cx = box.lowerLeftX + box.width / 2f
                    val cy = box.lowerLeftY + box.height / 2f
                    val m = com.tom_roush.pdfbox.util.Matrix.getRotateInstance(angle.toDouble(), cx, cy)
                    m.translate(-w / 2f, -size / 3f)
                    cs.setTextMatrix(m)
                    cs.showText(label)
                    cs.endText()
                }
            }
            doc.save(out)
        }
    }

    /** Champ d'un formulaire PDF : texte ou case à cocher. */
    data class FormField(val name: String, val label: String, val value: String, val checkbox: Boolean)

    fun formFields(src: File): List<FormField> = runCatching {
        load(src).use { doc ->
            val form = doc.documentCatalog.acroForm ?: return@use emptyList()
            form.fieldTree.mapNotNull { f ->
                val label = (f.alternateFieldName?.takeIf { it.isNotBlank() } ?: f.partialName ?: f.fullyQualifiedName).orEmpty()
                when (f) {
                    is com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField ->
                        if (f.isReadOnly) null else FormField(f.fullyQualifiedName, label, f.valueAsString.orEmpty(), false)
                    is com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox ->
                        if (f.isReadOnly) null else FormField(f.fullyQualifiedName, label, if (f.isChecked) "1" else "", true)
                    else -> null
                }
            }
        }
    }.getOrDefault(emptyList())

    fun fillForm(src: File, values: Map<String, String>, out: File) {
        load(src).use { doc ->
            val form = doc.documentCatalog.acroForm ?: throw IllegalStateException("Pas de formulaire")
            form.needAppearances = true
            values.forEach { (name, v) ->
                when (val f = form.getField(name)) {
                    is com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField -> runCatching { f.setValue(v) }
                    is com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox -> runCatching { if (v.isNotEmpty()) f.check() else f.unCheck() }
                    else -> {}
                }
            }
            runCatching { form.refreshAppearances() }
            doc.save(out)
        }
    }

    // ---------- Images ----------

    /** Charge une image en la réduisant (et en la remettant à l'endroit d'après la photo). */
    fun loadImage(file: File, maxSide: Int = 2200): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide * 2) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val rotation = runCatching {
            when (ExifInterface(file.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        val scale = minOf(1f, maxSide.toFloat() / maxOf(bmp.width, bmp.height))
        if (rotation == 0f && scale >= 1f) return bmp
        val m = Matrix().apply { postScale(scale, scale); postRotate(rotation) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }

    private fun jpegBytes(bmp: Bitmap, quality: Int): ByteArray {
        val opaque = if (bmp.hasAlpha()) {
            Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888).also {
                val c = android.graphics.Canvas(it); c.drawColor(Color.WHITE); c.drawBitmap(bmp, 0f, 0f, null)
            }
        } else bmp
        return ByteArrayOutputStream().also { opaque.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
    }

    /** Ajoute une page contenant [bmp]. [fitA4] : page A4 avec marges, sinon page à la taille de l'image. */
    private fun addImagePage(doc: PDDocument, bmp: Bitmap, quality: Int, fitA4: Boolean, pageW: Float? = null, pageH: Float? = null) {
        val img = JPEGFactory.createFromStream(doc, ByteArrayInputStream(jpegBytes(bmp, quality)))
        val landscape = bmp.width > bmp.height
        val rect = when {
            pageW != null && pageH != null -> PDRectangle(pageW, pageH)
            fitA4 -> if (landscape) PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width) else PDRectangle.A4
            else -> PDRectangle(bmp.width * 0.75f, bmp.height * 0.75f)
        }
        val page = PDPage(rect)
        doc.addPage(page)
        val margin = if (fitA4 && pageW == null) 18f else 0f
        val availW = rect.width - 2 * margin
        val availH = rect.height - 2 * margin
        val s = minOf(availW / bmp.width, availH / bmp.height)
        val w = bmp.width * s
        val h = bmp.height * s
        PDPageContentStream(doc, page).use { cs ->
            cs.drawImage(img, (rect.width - w) / 2, (rect.height - h) / 2, w, h)
        }
    }

    fun imagesToPdf(images: List<File>, out: File, fitA4: Boolean, onProgress: (Int, Int) -> Unit = { _, _ -> }) {
        PDDocument().use { doc ->
            images.forEachIndexed { i, f ->
                onProgress(i + 1, images.size)
                val bmp = loadImage(f) ?: return@forEachIndexed
                addImagePage(doc, bmp, 85, fitA4)
                bmp.recycle()
            }
            if (doc.numberOfPages == 0) error("Aucune image lisible")
            doc.save(out)
        }
    }

    /**
     * Compression forte : chaque page est transformée en image JPEG. Le fichier devient beaucoup plus léger,
     * mais le texte n'est plus sélectionnable. Idéal pour les documents scannés à envoyer sur WhatsApp.
     */
    suspend fun compress(engine: PdfEngine, out: File, widthPx: Int, quality: Int, onProgress: (Int, Int) -> Unit) {
        PDDocument().use { doc ->
            for (i in 0 until engine.pageCount) {
                onProgress(i + 1, engine.pageCount)
                val bmp = engine.renderForExport(i, widthPx) ?: continue
                val (pw, ph) = engine.pageSizes[i]
                addImagePage(doc, bmp, quality, fitA4 = false, pageW = pw.toFloat(), pageH = ph.toFloat())
                bmp.recycle()
            }
            doc.save(out)
        }
    }

    // ---------- Annotations ----------

    /**
     * Grave les annotations dans les pages (elles font ensuite partie du document,
     * visibles dans tous les lecteurs). [marks] : index de page → annotations.
     */
    fun applyMarks(src: File, marks: Map<Int, List<Mark>>, out: File) {
        load(src).use { doc ->
            for ((index, list) in marks) {
                if (list.isEmpty() || index !in 0 until doc.numberOfPages) continue
                val page = doc.getPage(index)
                val box = page.cropBox ?: page.mediaBox
                val rot = ((page.rotation % 360) + 360) % 360
                // Taille de la page telle qu'elle est affichée
                val dispW = if (rot == 90 || rot == 270) box.height else box.width

                fun map(p: P): Pair<Float, Float> {
                    val (u, v) = when (rot) {
                        90 -> p.y to 1f - p.x
                        180 -> 1f - p.x to 1f - p.y
                        270 -> 1f - p.y to p.x
                        else -> p.x to p.y
                    }
                    return box.lowerLeftX + u * box.width to box.lowerLeftY + (1f - v) * box.height
                }

                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    for (m in list) when (m) {
                        is StrokeMark -> {
                            if (m.points.size < 2) continue
                            cs.saveGraphicsState()
                            if (m.highlighter) {
                                val gs = PDExtendedGraphicsState().apply { strokingAlphaConstant = 0.35f; nonStrokingAlphaConstant = 0.35f }
                                cs.setGraphicsStateParameters(gs)
                            }
                            cs.setStrokingColor(Color.red(m.color) / 255f, Color.green(m.color) / 255f, Color.blue(m.color) / 255f)
                            cs.setLineWidth(m.width * dispW)
                            cs.setLineCapStyle(if (m.highlighter) 2 else 1)
                            cs.setLineJoinStyle(1)
                            val (x0, y0) = map(m.points[0])
                            cs.moveTo(x0, y0)
                            for (k in 1 until m.points.size) {
                                val (x, y) = map(m.points[k]); cs.lineTo(x, y)
                            }
                            cs.stroke()
                            cs.restoreGraphicsState()
                        }
                        is TextMark -> {
                            val font = PDType1Font.HELVETICA
                            val size = m.size * dispW
                            cs.setNonStrokingColor(Color.red(m.color) / 255f, Color.green(m.color) / 255f, Color.blue(m.color) / 255f)
                            m.text.split('\n').forEachIndexed { line, raw ->
                                val txt = encodable(font, raw)
                                if (txt.isBlank()) return@forEachIndexed
                                val top = P(m.pos.x, m.pos.y + (line + 0.8f) * m.size * 1.25f * dispW / displayHeight(box, rot))
                                val (x, y) = map(top)
                                cs.beginText()
                                cs.setFont(font, size)
                                cs.newLineAtOffset(x, y)
                                cs.showText(txt)
                                cs.endText()
                            }
                        }
                        is ImageMark -> {
                            val img = LosslessFactory.createFromImage(doc, m.bitmap)
                            val w = m.w * dispW
                            val h = w * m.ratio
                            val (x, yTop) = map(m.pos)
                            if (rot == 0) cs.drawImage(img, x, yTop - h, w, h)
                            else cs.drawImage(img, x, yTop - h, w, h) // pages tournées : posée sans rotation
                        }
                        is ShapeMark -> {
                            cs.saveGraphicsState()
                            cs.setStrokingColor(Color.red(m.color) / 255f, Color.green(m.color) / 255f, Color.blue(m.color) / 255f)
                            cs.setLineWidth(m.width * dispW); cs.setLineCapStyle(1); cs.setLineJoinStyle(1)
                            shapePoints(m, dispW / displayHeight(box, rot)).forEach { trace ->
                                trace.forEachIndexed { k, p -> val (x, y) = map(p); if (k == 0) cs.moveTo(x, y) else cs.lineTo(x, y) }
                                cs.stroke()
                            }
                            cs.restoreGraphicsState()
                        }
                        is FixMark -> {
                            val l = m.line
                            val (x1, y1) = map(P(l.l - 0.002f, l.t)); val (x2, y2) = map(P(l.r + 0.002f, l.b))
                            cs.setNonStrokingColor(Color.red(m.background) / 255f, Color.green(m.background) / 255f, Color.blue(m.background) / 255f)
                            cs.addRect(minOf(x1, x2), minOf(y1, y2), kotlin.math.abs(x2 - x1), kotlin.math.abs(y2 - y1)); cs.fill()
                            val font = when { l.serif && l.bold -> PDType1Font.TIMES_BOLD; l.serif -> PDType1Font.TIMES_ROMAN; l.bold -> PDType1Font.HELVETICA_BOLD; else -> PDType1Font.HELVETICA }
                            val txt = encodable(font, m.text)
                            if (txt.isNotBlank()) {
                                // même longueur de texte = même largeur que l'original, sans jamais sortir de la page
                                var size = l.size * dispW
                                val large = runCatching { font.getStringWidth(txt) / 1000f * size }.getOrDefault(0f)
                                val place = (0.985f - l.l) * dispW
                                if (large > place && place > 0f) size *= place / large
                                val hauteur = l.b - l.t
                                val (x, y) = map(P(l.l, l.b - hauteur * 0.22f))
                                cs.setNonStrokingColor(Color.red(m.color) / 255f, Color.green(m.color) / 255f, Color.blue(m.color) / 255f)
                                cs.beginText(); cs.setFont(font, size)
                                if (rot == 0) cs.newLineAtOffset(x, y)
                                else cs.setTextMatrix(com.tom_roush.pdfbox.util.Matrix.getRotateInstance(Math.toRadians(rot.toDouble()), x, y))
                                cs.showText(txt); cs.endText()
                            }
                        }
                        is BoxMark -> {
                            val (x1, y1) = map(m.a)
                            val (x2, y2) = map(m.b)
                            cs.setNonStrokingColor(Color.red(m.color) / 255f, Color.green(m.color) / 255f, Color.blue(m.color) / 255f)
                            cs.addRect(minOf(x1, x2), minOf(y1, y2), kotlin.math.abs(x2 - x1), kotlin.math.abs(y2 - y1))
                            cs.fill()
                        }
                    }
                }
            }
            doc.save(out)
        }
        val masquees = marks.filter { (_, l) -> l.any { it is BoxMark } }.keys
        if (masquees.isNotEmpty()) aplatir(out, masquees)
    }

    /**
     * Remplace des pages par leur image : le texte et les images d'origine disparaissent du fichier.
     * Indispensable après un masquage, sinon l'information resterait lisible sous le rectangle.
     */
    private fun aplatir(file: File, pages: Set<Int>) {
        val images = HashMap<Int, File>()
        android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            android.graphics.pdf.PdfRenderer(fd).use { r ->
                for (i in pages) if (i in 0 until r.pageCount) r.openPage(i).use { p ->
                    val w = 1900; val h = (w.toLong() * p.height / p.width.coerceAtLeast(1)).toInt().coerceIn(100, 4200)
                    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    b.eraseColor(Color.WHITE)
                    p.render(b, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    val f = File.createTempFile("masque", ".jpg", file.parentFile)
                    f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                    b.recycle(); images[i] = f
                }
            }
        }
        val propre = File(file.parentFile, file.name + ".propre")
        load(file).use { doc ->
            val neuf = PDDocument()
            neuf.use {
                for (i in 0 until doc.numberOfPages) {
                    val img = images[i]
                    if (img == null) neuf.importPage(doc.getPage(i))
                    else {
                        val o = doc.getPage(i); val b = o.cropBox ?: o.mediaBox
                        val tourne = ((o.rotation % 180) + 180) % 180 == 90
                        val w = if (tourne) b.height else b.width; val h = if (tourne) b.width else b.height
                        val page = com.tom_roush.pdfbox.pdmodel.PDPage(PDRectangle(w, h)); neuf.addPage(page)
                        val x = com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory.createFromStream(neuf, img.inputStream())
                        PDPageContentStream(neuf, page).use { cs -> cs.drawImage(x, 0f, 0f, w, h) }
                    }
                }
                // nouveau fichier : aucune trace des anciennes pages (une simple mise à jour les garderait)
                neuf.save(propre)
            }
        }
        images.values.forEach { it.delete() }
        propre.copyTo(file, overwrite = true); propre.delete()
    }

    /** Points d'une forme, entre 0 et 1 ; [ratio] = largeur / hauteur de la page. */
    fun shapePoints(m: ShapeMark, ratio: Float): List<List<P>> = when (m.kind) {
        Shape.RECT -> listOf(listOf(m.a, P(m.b.x, m.a.y), m.b, P(m.a.x, m.b.y), m.a))
        Shape.OVAL -> {
            val cx = (m.a.x + m.b.x) / 2; val cy = (m.a.y + m.b.y) / 2; val rx = (m.b.x - m.a.x) / 2; val ry = (m.b.y - m.a.y) / 2
            listOf(List(73) { k -> val t = k / 72.0 * 2 * Math.PI; P(cx + rx * Math.cos(t).toFloat(), cy + ry * Math.sin(t).toFloat()) })
        }
        Shape.LINE -> listOf(listOf(m.a, m.b))
        Shape.ARROW -> {
            val dx = (m.b.x - m.a.x).toDouble(); val dy = (m.b.y - m.a.y).toDouble() / ratio
            val ang = Math.atan2(dy, dx); val t = (0.018 + m.width * 2.2).coerceAtMost(0.08)
            fun aile(s: Int) = P(m.b.x - (t * Math.cos(ang + s * 0.5)).toFloat(), m.b.y - (t * Math.sin(ang + s * 0.5) * ratio).toFloat())
            listOf(listOf(m.a, m.b), listOf(aile(1), m.b, aile(-1)))
        }
    }

    /**
     * PDF « cherchable » : ajoute sous chaque ligne reconnue un texte invisible, à la même place.
     * La page ne change pas à l'œil, mais on peut y chercher, sélectionner et copier le texte.
     */
    fun makeSearchable(src: File, pages: List<OcrPage>, out: File) {
        load(src).use { doc ->
            val font = PDType1Font.HELVETICA
            pages.forEachIndexed { index, ocr ->
                if (index >= doc.numberOfPages || ocr.lines.isEmpty()) return@forEachIndexed
                val page = doc.getPage(index)
                val box = page.cropBox ?: page.mediaBox
                val rot = ((page.rotation % 360) + 360) % 360
                val dispW = if (rot == 90 || rot == 270) box.height else box.width
                val dispH = displayHeight(box, rot)
                fun map(p: P): Pair<Float, Float> {
                    val (u, v) = when (rot) {
                        90 -> p.y to 1f - p.x
                        180 -> 1f - p.x to 1f - p.y
                        270 -> 1f - p.y to p.x
                        else -> p.x to p.y
                    }
                    return box.lowerLeftX + u * box.width to box.lowerLeftY + (1f - v) * box.height
                }
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.beginText()
                    cs.setRenderingMode(com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode.NEITHER)
                    for (line in ocr.lines) {
                        val txt = encodable(font, line.text)
                        if (txt.isBlank()) continue
                        val height = (line.b - line.t) * dispH
                        val width = (line.r - line.l) * dispW
                        if (height <= 0f || width <= 0f) continue
                        val size = height * 0.85f
                        val natural = font.getStringWidth(txt) / 1000f * size
                        val sx = if (natural > 0f) width / natural * size else size
                        val (x, y) = map(P(line.l, line.b - (line.b - line.t) * 0.18f))
                        cs.setFont(font, 1f)
                        cs.setTextMatrix(com.tom_roush.pdfbox.util.Matrix(sx, 0f, 0f, size, x, y))
                        cs.showText(txt)
                    }
                    cs.endText()
                }
            }
            doc.save(out)
        }
    }

    private fun displayHeight(box: PDRectangle, rot: Int) = if (rot == 90 || rot == 270) box.width else box.height

    /** Retire les caractères que la police standard ne sait pas écrire (émojis, etc.). */
    private fun encodable(font: PDType1Font, s: String): String {
        val cleaned = s.replace('’', '\'').replace('‘', '\'').replace('“', '"').replace('”', '"')
            .replace('–', '-').replace('—', '-').replace(' ', ' ').replace('\t', ' ')
        val sb = StringBuilder()
        for (ch in cleaned) {
            if (runCatching { font.encode(ch.toString()) }.isSuccess) sb.append(ch)
        }
        return sb.toString()
    }
}
