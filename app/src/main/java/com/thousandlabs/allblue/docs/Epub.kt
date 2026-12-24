package com.thousandlabs.allblue.docs

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.util.zip.ZipFile

/** Livre EPUB décompressé dans le cache : liste des chapitres dans l'ordre de lecture. */
class EpubBook(val dir: File, val chapters: List<File>, val title: String)

object Epub {
    private const val MAX_DECOMPRESSE = 1_000_000_000L
    private val PAGES = setOf("html", "htm", "xhtml", "xht", "xml", "svg")

    private fun dans(dir: File, f: File) = f.canonicalPath.startsWith(dir.canonicalPath + File.separator)

    /** Un livre n'a pas besoin de programme : scripts, cadres et adresses « javascript: » sont retirés avant l'affichage. */
    private fun sansScript(f: File) {
        if (f.length() > 30_000_000L) return
        // octets gardés tels quels (ISO-8859-1) : l'encodage du livre n'est pas modifié
        val brut = f.readBytes()
        val utf16 = brut.size > 1 && (brut[0] == 0xFF.toByte() && brut[1] == 0xFE.toByte() || brut[0] == 0xFE.toByte() && brut[1] == 0xFF.toByte())
        val jeu = if (utf16) Charsets.UTF_16 else Charsets.ISO_8859_1
        val t = String(brut, jeu)
        val propre = t
            .replace(Regex("<(\\w+:)?script\\b[^>]*/>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<(\\w+:)?script\\b.*?</(\\w+:)?script\\s*>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("<(/?)(\\w+:)?(script|iframe|object|embed)\\b", RegexOption.IGNORE_CASE), "<$1span")
            // seulement à l'intérieur des balises : le texte du livre n'est jamais touché
            .replace(Regex("<[a-zA-Z][^>]*>")) { m ->
                m.value.replace(Regex("([\\s\"'/])on([a-zA-Z]+\\s*=)", RegexOption.IGNORE_CASE), "$1data-on$2")
                    .replace(Regex("(=\\s*[\"']?\\s*)javascript\\s*:", RegexOption.IGNORE_CASE), "$1#")
            }
        if (propre != t) f.writeBytes(propre.toByteArray(jeu))
    }

    fun open(file: File, cacheRoot: File): EpubBook {
        val dir = File(cacheRoot, "epub/" + (file.absolutePath + file.lastModified()).hashCode().toString(16))
        val ready = File(dir, ".pret2")
        if (!ready.exists()) {
            dir.deleteRecursively(); dir.mkdirs()
            var total = 0L
            ZipFile(file).use { zip ->
                for (e in zip.entries()) {
                    if (e.isDirectory) continue
                    val out = File(dir, e.name)
                    // sécurité : on refuse les chemins qui sortent du dossier
                    if (!dans(dir, out)) continue
                    out.parentFile?.mkdirs()
                    zip.getInputStream(e).use { input ->
                        out.outputStream().use { sortie ->
                            val b = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(b)
                                if (n < 0) break
                                total += n
                                // sécurité : un petit fichier piégé peut se décompresser en des dizaines de Go
                                if (total > MAX_DECOMPRESSE) { dir.deleteRecursively(); error("Livre trop volumineux") }
                                sortie.write(b, 0, n)
                            }
                        }
                    }
                    if (e.name.substringAfterLast('.', "").lowercase() in PAGES) runCatching { sansScript(out) }.onFailure { out.delete() }
                }
            }
            ready.writeText("ok")
        }
        val container = File(dir, "META-INF/container.xml").takeIf { it.exists() }?.readText() ?: error("EPUB illisible")
        val opfPath = Regex("full-path=\"([^\"]+)\"").find(container)?.groupValues?.get(1) ?: error("EPUB illisible")
        val opf = File(dir, opfPath).takeIf { dans(dir, it) } ?: error("EPUB illisible")
        val base = opf.parentFile ?: dir
        val manifest = HashMap<String, String>()
        val spine = ArrayList<String>()
        var title = file.nameWithoutExtension
        val p = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(opf.readText().reader())
        }
        var inTitle = false
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name.substringAfter(':')) {
                    "item" -> {
                        val id = p.getAttributeValue(null, "id"); val href = p.getAttributeValue(null, "href")
                        if (id != null && href != null) manifest[id] = java.net.URLDecoder.decode(href, "UTF-8")
                    }
                    "itemref" -> p.getAttributeValue(null, "idref")?.let { spine.add(it) }
                    "title" -> inTitle = true
                }
                XmlPullParser.TEXT -> if (inTitle && p.text.isNotBlank()) { title = p.text.trim(); inTitle = false }
                XmlPullParser.END_TAG -> if (p.name.substringAfter(':') == "title") inTitle = false
            }
        }
        val chapters = spine.mapNotNull { manifest[it] }.map { File(base, it.substringBefore('#')) }.filter { it.isFile && dans(dir, it) }
        if (chapters.isEmpty()) error("Aucun chapitre lisible")
        return EpubBook(dir, chapters, title)
    }
}
