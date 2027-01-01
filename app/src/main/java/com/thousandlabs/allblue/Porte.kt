package com.thousandlabs.allblue

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.thousandlabs.allblue.data.Doc
import com.thousandlabs.allblue.data.DocType
import com.thousandlabs.allblue.data.Feature
import com.thousandlabs.allblue.data.Files
import com.thousandlabs.allblue.data.Prefs
import com.thousandlabs.allblue.data.typeOf
import kotlinx.coroutines.flow.MutableSharedFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

/** Le document ouvert dans le lecteur, et les ordres qu'Atlas lui envoie. */
object Lecteur {
    class Etat(val chemin: String, val page: Int, val pages: Int, val lit: Boolean)
    class Ordre(val quoi: String, val n: Int = 0, val mot: String = "")
    @Volatile var etat: Etat? = null
    val ordres = MutableSharedFlow<Ordre>(extraBufferCapacity = 8)
    /** Un ordre à faire dès que ce document sera ouvert : (chemin, ordre). */
    @Volatile private var apres: Pair<String, Ordre>? = null
    fun plusTard(chemin: String, o: Ordre) { apres = chemin to o }
    fun prendre(chemin: String): Ordre? = apres?.takeIf { it.first == chemin }?.second?.also { apres = null }
}

/**
 * La porte d'Atlas : seul l'assistant Atlas, reconnu à son certificat, peut chercher un document par son nom, l'ouvrir et commander la lecture.
 * Elle ne rend jamais le contenu d'un document, n'en modifie aucun, et l'utilisateur peut la fermer dans les réglages.
 */
class Porte : ContentProvider() {
    private val main = Handler(Looper.getMainLooper())
    /** Android ouvre cette porte avant que l'appli ait fini de démarrer : sans cette ligne, une première demande pouvait échouer. */
    override fun onCreate(): Boolean { context?.let { Prefs.init(it.applicationContext ?: it) }; return true }

    private fun estAtlas(c: Context, uid: Int): Boolean = runCatching {
        val m = c.packageManager; val p = m.getPackagesForUid(uid); if (p == null || p.size != 1 || p[0] != ATLAS) return false
        @Suppress("DEPRECATION") val s = if (Build.VERSION.SDK_INT >= 28) { val i = m.getPackageInfo(ATLAS, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo ?: return false; if (i.hasMultipleSigners()) return false; i.apkContentsSigners } else m.getPackageInfo(ATLAS, PackageManager.GET_SIGNATURES).signatures
        s != null && s.size == 1 && MessageDigest.getInstance("SHA-256").digest(s[0].toByteArray()).joinToString("") { "%02X".format(it) } == EMPREINTE
    }.getOrDefault(false)

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val c = context; if (c == null || !estAtlas(c, Binder.getCallingUid())) throw SecurityException("refus")
        val id = Binder.clearCallingIdentity()
        val r = try { if (!Feature.ATLAS.enabled) non("La porte d'Atlas est fermée dans All Blue. Ouvrez-la dans Réglages.").put("ouvrir", true) else faire(c, method, extras ?: Bundle()) }
        catch (e: Exception) { non("All Blue n'a pas pu faire ça.") } finally { Binder.restoreCallingIdentity(id) }
        return Bundle().apply { putString("r", r.toString()) }
    }

    private fun v(b: Bundle, k: String, max: Int) = (runCatching { b.getString(k) }.getOrNull() ?: "").replace(Regex("[\\x00-\\x1F\\x7F]"), " ").trim().take(max)
    private fun oui(dit: String = "") = JSONObject().put("ok", true).put("dit", dit)
    private fun non(dit: String) = JSONObject().put("ok", false).put("dit", dit)

    private fun faire(c: Context, action: String, b: Bundle): JSONObject = when (action) {
        "etat" -> oui().put("v", 1).put("acces", Files.hasAllFilesAccess()).also { o -> Lecteur.etat?.let { e -> o.put("doc", fiche(File(e.chemin)).put("page", e.page + 1).put("pages", e.pages).put("lit", e.lit)) } }
        "chercher" -> { val l = chercher(v(b, "q", 120), (v(b, "max", 3).toIntOrNull() ?: 8).coerceIn(1, 20)); oui().put("acces", Files.hasAllFilesAccess()).put("docs", JSONArray().also { a -> l.forEach { a.put(fiche(it)) } }) }
        "ouvrir" -> trouver(v(b, "id", 40))?.let { f -> val p = v(b, "page", 5).toIntOrNull(); if (p != null) Lecteur.plusTard(f.absolutePath, Lecteur.Ordre("page", p.coerceIn(1, 99999) - 1)); montrer(f); oui().put("ouvrir", true) } ?: non("Je ne retrouve plus ce document. Cherchez-le à nouveau.")
        // le document lui-même, prêté en lecture seule à Atlas, qui le passe à Sunny Deck après l'accord de l'utilisateur
        "preter" -> trouver(v(b, "id", 40))?.let { f -> val u = Files.uriFor(c, f); c.grantUriPermission(ATLAS, u, Intent.FLAG_GRANT_READ_URI_PERMISSION); oui().put("uri", u.toString()).put("nom", f.name) } ?: non("Je ne retrouve plus ce document. Cherchez-le à nouveau.")
        "lecture" -> lecture(v(b, "a", 10), v(b, "n", 6), v(b, "s", 80), v(b, "id", 40))
        else -> non("All Blue ne connaît pas cette action.")
    }

    private fun lecture(a: String, n: String, s: String, id: String): JSONObject {
        if (!a.matches(Regex("lire|pause|page|mot|reprendre"))) return non("Ordre inconnu.")
        val e = Lecteur.etat; val vise = id.takeIf { it.isNotEmpty() }?.let { trouver(it) ?: return non("Je ne retrouve plus ce document. Cherchez-le à nouveau.") }
        if (a == "pause") return if (e == null || !e.lit) non("Aucune lecture n'est en cours.") else { Lecteur.ordres.tryEmit(Lecteur.Ordre("pause")); oui("Lecture en pause.") }
        val f = vise ?: e?.let { File(it.chemin) } ?: Prefs.recents.value.firstOrNull { File(it).isFile }?.let { File(it) } ?: return non("Aucun document récent dans All Blue.")
        val ouvert = e != null && e.chemin == f.absolutePath; val pdf = typeOf(f.name) == DocType.PDF; val page = Prefs.lastPage(f.absolutePath)
        if (a == "reprendre") { montrer(f); return oui(if (pdf && page > 0) "J'ouvre « ${f.nameWithoutExtension} » à la page ${page + 1}." else "J'ouvre « ${f.nameWithoutExtension} ».").put("ouvrir", true).put("doc", fiche(f)) }
        if (!pdf) return non("Dans All Blue, la voix, les pages et la recherche par Atlas ne marchent que sur les PDF.")
        val o = when (a) { "page" -> { val p = if (n.startsWith("+") || n.startsWith("-")) (if (ouvert) e!!.page else page) + (n.toIntOrNull() ?: 0) else (n.toIntOrNull() ?: return non("Quelle page ?")) - 1; if (ouvert && p >= e!!.pages) return non("Ce document n'a que ${e.pages} pages."); Lecteur.Ordre("page", p.coerceIn(0, 99999)) }
            "mot" -> if (s.length < 2) return non("Quel mot ?") else Lecteur.Ordre("mot", mot = s); else -> Lecteur.Ordre("lire") }
        if (ouvert) Lecteur.ordres.tryEmit(o) else Lecteur.plusTard(f.absolutePath, o); montrer(f)
        return oui(when (a) { "page" -> "Page ${o.n + 1}."; "mot" -> "Je cherche « $s » dans « ${f.nameWithoutExtension} »."; else -> "Je lis « ${f.nameWithoutExtension} » à voix haute." }).put("ouvrir", true).put("doc", fiche(f))
    }
    /** Prépare l'écran. L'appli s'ouvre ensuite par son icône, lancée par Atlas. */
    private fun montrer(f: File) { main.post { Nav.open(Doc(f, f.name)) } }

    // ---------- Recherche par nom ----------
    private fun repere(f: File) = MessageDigest.getInstance("SHA-256").digest(f.absolutePath.toByteArray()).take(12).joinToString("") { "%02x".format(it) }.also { vus[it] = f.absolutePath }
    private fun fiche(f: File) = JSONObject().put("id", repere(f)).put("nom", f.name).put("dossier", f.parentFile?.name.orEmpty().let { if (it == "0") "Stockage" else it }).put("date", f.lastModified()).put("type", typeOf(f.name).label).put("page", Prefs.lastPage(f.absolutePath) + 1)
    private fun trouver(id: String): File? { if (!id.matches(Regex("[0-9a-f]{24}"))) return null; if (vus[id] == null) (Prefs.recents.value + Prefs.favorites.value).forEach { repere(File(it)) }; return vus[id]?.let { File(it) }?.takeIf { it.isFile } }
    private val accents = Regex("\\p{Mn}+")
    private fun simple(s: String) = accents.replace(Normalizer.normalize(s.lowercase().replace("œ", "oe"), Normalizer.Form.NFD), "").split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
    private val vides = setOf("le", "la", "les", "l", "de", "du", "des", "d", "un", "une", "et", "en", "sur", "pdf", "document", "fichier", "mon", "ma", "mes", "au", "a", "docx", "pptx")
    private fun proche(a: String, b: String): Boolean { if (a == b) return true; if (a.length < 4 || b.length < 4) return false; if (a.startsWith(b) || b.startsWith(a)) return true; if (kotlin.math.abs(a.length - b.length) > 2) return false
        var p = IntArray(b.length + 1) { it }; for (i in 1..a.length) { val c = IntArray(b.length + 1); c[0] = i; for (j in 1..b.length) c[j] = minOf(p[j] + 1, c[j - 1] + 1, p[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1); p = c }; return p[b.length] <= if (maxOf(a.length, b.length) > 7) 2 else 1 }
    /** Récents et favoris d'abord, puis tout le stockage. Sans nom : les derniers documents ouverts. */
    private fun chercher(q: String, max: Int): List<File> {
        val recents = Prefs.recents.value; val connus = (recents + Prefs.favorites.value).distinct().map { File(it) }.filter { it.isFile }; val mots = simple(q).let { m -> m.filter { it !in vides }.ifEmpty { m } }; if (mots.isEmpty()) return connus.take(max)
        fun note(f: File): Double { val n = simple(f.nameWithoutExtension); val k = mots.count { a -> n.any { proche(a, it) } }; if (k == 0) return 0.0; val exact = mots.count { it in n }; return k.toDouble() / mots.size + .1 * exact / mots.size - .01 * (n.size - k).coerceIn(0, 8) + (if (f.absolutePath in recents) .06 else 0.0) + if (Prefs.isFavorite(f.absolutePath)) .05 else 0.0 }
        val tous = LinkedHashMap<String, File>(); connus.forEach { tous[it.absolutePath] = it }; if (Files.hasAllFilesAccess()) Files.walkDocuments(20000).forEach { tous.putIfAbsent(it.absolutePath, it) }
        val l = tous.values.map { it to note(it) }.filter { it.second >= .5 }.sortedWith(compareByDescending<Pair<File, Double>> { Math.round(it.second * 25) }.thenByDescending { it.first.lastModified() }); val t = l.firstOrNull()?.second ?: return emptyList()
        // le même document copié à deux endroits ne fait qu'une ligne
        return l.filter { it.second >= t - .3 }.map { it.first }.distinctBy { it.name.lowercase() + it.length() }.take(max)
    }

    // Aucune table ni aucun fichier : la porte ne répond qu'à call().
    override fun query(u: Uri, a: Array<String>?, b: String?, c: Array<String>?, d: String?): Cursor? = throw SecurityException("refus")
    override fun getType(u: Uri): String? = null
    override fun insert(u: Uri, v: ContentValues?): Uri? = throw SecurityException("refus")
    override fun delete(u: Uri, a: String?, b: Array<String>?): Int = throw SecurityException("refus")
    override fun update(u: Uri, v: ContentValues?, a: String?, b: Array<String>?): Int = throw SecurityException("refus")

    companion object {
        private const val ATLAS = "com.thousandlabs.atlas"; private const val EMPREINTE = "678CE79530CD1FC02823E8BFBE362A2C2077738DE668BC6F7D3EF43BAC86F079"
        private val vus = ConcurrentHashMap<String, String>()
    }
}
