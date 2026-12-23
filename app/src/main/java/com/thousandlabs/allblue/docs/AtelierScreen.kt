package com.thousandlabs.allblue.docs

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.print.PdfDirect
import android.print.PrintAttributes
import android.util.Base64
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.thousandlabs.allblue.Nav
import com.thousandlabs.allblue.Screen
import com.thousandlabs.allblue.data.Doc
import com.thousandlabs.allblue.data.DocType
import com.thousandlabs.allblue.data.Feature
import com.thousandlabs.allblue.data.Files
import com.thousandlabs.allblue.data.Prefs
import com.thousandlabs.allblue.data.Vignettes
import com.thousandlabs.allblue.ui.Accent
import com.thousandlabs.allblue.ui.BarBg
import com.thousandlabs.allblue.ui.ConfirmDialog
import com.thousandlabs.allblue.ui.LocalPalette
import com.thousandlabs.allblue.ui.TextDim
import com.thousandlabs.allblue.ui.TextMain
import com.thousandlabs.allblue.ui.ViewerBg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.OutputStream

/** Adresse interne : rien ne sort du téléphone, chaque demande est servie depuis l'appli. */
private const val ORIGINE = "https://allblue.local"

/** Reçoit les messages de l'atelier (page web locale). Les appels arrivent hors du fil principal. */
private class Pont(private val context: Context, private val surMessage: (String, String, File?) -> Unit) {
    private var sortie: OutputStream? = null
    private var fichier: File? = null
    private var usage = ""
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private fun dire(type: String, texte: String = "", f: File? = null) = main.post { surMessage(type, texte, f) }

    @JavascriptInterface fun charge(json: String) { dire("charge", json) }
    @JavascriptInterface fun modifie(oui: Boolean) { dire("modifie", if (oui) "1" else "") }
    @JavascriptInterface fun erreur(message: String) { dire("erreur", message) }
    @JavascriptInterface fun page(n: Int, total: Int) { dire("page", "$n/$total") }
    @JavascriptInterface fun quitter() { dire("quitter") }
    @JavascriptInterface fun commande(nom: String) { dire("commande", nom) }

    @JavascriptInterface fun debut(usage: String, nom: String) {
        runCatching { sortie?.close() }
        this.usage = "$usage|$nom"
        fichier = File(File(context.cacheDir, "travail").apply { mkdirs() }, "atelier_${System.nanoTime()}")
        sortie = fichier!!.outputStream().buffered()
    }
    @JavascriptInterface fun morceau(base64: String) { sortie?.write(Base64.decode(base64, Base64.DEFAULT)) }
    @JavascriptInterface fun fin(taille: Int) {
        val f = fichier ?: return
        runCatching { sortie?.close() }
        sortie = null
        if (f.length() == taille.toLong()) dire("fichier", usage, f) else { f.delete(); dire("erreur", "!Le fichier n'a pas été reçu en entier") }
    }
}

private fun typeMime(chemin: String) = when (chemin.substringAfterLast('.')) {
    "html" -> "text/html"; "js" -> "text/javascript"; "css" -> "text/css"; "woff" -> "font/woff"; "json" -> "application/json"
    else -> "application/octet-stream"
}

/** Format dans lequel l'atelier enregistre : les anciens formats deviennent leur équivalent actuel. */
private fun extensionSortie(doc: Doc): String = when (val e = doc.name.substringAfterLast('.', "").lowercase()) {
    "doc", "rtf", "odt" -> "docx"
    "xls", "csv" -> "xlsx"
    "ppt", "pps", "odp" -> "pptx"
    else -> e
}

/** Lecture et modification des Word, Excel et PowerPoint. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AtelierScreen(doc: Doc, commencerEdition: Boolean = false) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val palette = LocalPalette.current
    val favorites by Prefs.favorites.collectAsState()
    val chemin = doc.file.absolutePath
    val isFav = chemin in favorites
    val diapos = doc.type == DocType.POWERPOINT

    var secours by remember { mutableStateOf(false) }
    var enPanne by remember { mutableStateOf(false) }
    if (secours) { OfficeScreen(doc, onAtelier = if (enPanne) null else ({ secours = false })); return }

    var edition by remember { mutableStateOf(commencerEdition) }
    var pret by remember { mutableStateOf(false) }
    var dirty by remember { mutableStateOf(false) }
    var tour by remember { mutableIntStateOf(0) } // recharge la page web quand il change
    var page by remember { mutableIntStateOf(if (Feature.RESUME.enabled) Prefs.lastPage(chemin) + 1 else 1) }
    var pages by remember { mutableIntStateOf(0) }
    var web by remember { mutableStateOf<WebView?>(null) }
    var menu by remember { mutableStateOf(false) }
    var menuEnregistrer by remember { mutableStateOf(false) }
    var recherche by remember { mutableStateOf(false) }
    var mot by remember { mutableStateOf("") }
    var trouves by remember { mutableStateOf("") }
    var presente by remember { mutableStateOf(false) }
    var quitter by remember { mutableStateOf<(() -> Unit)?>(null) }
    var enCopie by remember { mutableStateOf(false) }
    var nuit by remember { mutableStateOf(palette.dark) }

    fun js(code: String, retour: ((String) -> Unit)? = null) {
        web?.evaluateJavascript("window.atelier?$code:null") { r -> retour?.invoke(r.orEmpty().trim('"')) }
    }

    fun lire() { edition = false; dirty = false; if (diapos) { pret = false; tour++ } else js("atelier.modifier(false)") }
    fun modifier() { recherche = false; edition = true; if (diapos) { pret = false; tour++ } else js("atelier.modifier(true)") }
    fun sortir(action: () -> Unit) { if (edition && dirty) quitter = action else action() }

    BackHandler {
        when {
            presente -> { presente = false }
            recherche -> { recherche = false; mot = ""; trouves = ""; js("atelier.chercher('',0)") }
            edition -> sortir { if (dirty && !diapos) Nav.reopen(doc) else lire() }
            else -> Nav.pop()
        }
    }

    // Présentation : plein écran, à l'horizontale, écran allumé
    LaunchedEffect(presente) {
        if (!pret && !presente) return@LaunchedEffect
        js("atelier.presenter($presente)")
        activity?.window?.let { w ->
            val c = WindowCompat.getInsetsController(w, w.decorView)
            if (presente) {
                c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                c.hide(WindowInsetsCompat.Type.systemBars())
            } else c.show(WindowInsetsCompat.Type.systemBars())
        }
        activity?.requestedOrientation = if (presente) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    DisposableEffect(web) {
        web?.keepScreenOn = Feature.KEEP_SCREEN.enabled
        onDispose { web?.keepScreenOn = false }
    }
    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { w -> WindowCompat.getInsetsController(w, w.decorView).show(WindowInsetsCompat.Type.systemBars()) }
        }
    }

    // ---------- Fichiers rendus par l'atelier ----------
    fun recevoir(usage: String, f: File) {
        val sorte = usage.substringBefore('|')
        val nom = usage.substringAfter('|')
        scope.launch {
            when (sorte) {
                "enregistrer" -> {
                    val ext = extensionSortie(doc)
                    val autreFormat = ext != doc.name.substringAfterLast('.', "").lowercase()
                    val r = runCatching {
                        withContext(Dispatchers.IO) {
                            if (enCopie || autreFormat) {
                                val out = Files.siblingName(doc.file, "modifié", ext)
                                f.copyTo(out, overwrite = true); f.delete(); Doc(out, out.name)
                            } else Files.replaceDocument(context, doc, f)
                        }
                    }
                    Nav.busy.value = null
                    r.onSuccess { d ->
                        Prefs.addRecent(d.file.absolutePath)
                        if (d.file == doc.file) {
                            js("atelier.enregistre()"); dirty = false
                            Files.toast(context, "Modifications enregistrées")
                        } else { Files.toast(context, "Enregistré : ${d.name}"); Nav.reopen(d) }
                    }.onFailure { Files.toast(context, "L'enregistrement a échoué : le fichier d'origine n'a pas été touché.") }
                }
                "pdf" -> {
                    val out = withContext(Dispatchers.IO) { Files.freeName(doc.file, "pdf").also { f.copyTo(it, overwrite = true); f.delete() } }
                    Nav.busy.value = null
                    Files.toast(context, "PDF créé : ${out.name}")
                    Prefs.addRecent(out.absolutePath)
                    Nav.push(Screen.Viewer(Doc(out, out.name)))
                }
                else -> {
                    val out = withContext(Dispatchers.IO) {
                        val base = File(Files.outputFolder(), Files.sanitize(nom.ifBlank { "export" }))
                        val libre = if (base.exists()) Files.siblingName(base, "copie") else base
                        f.copyTo(libre, overwrite = true); f.delete(); libre
                    }
                    Files.toast(context, "Enregistré dans Documents/All Blue : ${out.name}")
                }
            }
        }
    }

    fun enregistrer(copie: Boolean) { enCopie = copie; Nav.busy.value = "Enregistrement…"; js("atelier.enregistrer()") }

    fun exporterPdf() {
        if (!diapos) { Nav.busy.value = "Création du PDF…"; js("atelier.pdf()"); return }
        val vue = web ?: return
        Nav.busy.value = "Création du PDF…"
        js("atelier.imprimer()") { taille ->
            val l = taille.substringBefore('x').toFloatOrNull() ?: 1280f
            val h = taille.substringAfter('x').toFloatOrNull() ?: 720f
            scope.launch {
                delay(900L + pages * 60L)
                val format = PrintAttributes.MediaSize("DIAPO", "Diapo", (l / 96f * 1000).toInt() + 1, (h / 96f * 1000).toInt() + 1)
                val attributs = PrintAttributes.Builder().setMediaSize(format)
                    .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300)).setMinMargins(PrintAttributes.Margins.NO_MARGINS).build()
                val tmp = File(File(context.cacheDir, "travail").apply { mkdirs() }, "diapos_${System.nanoTime()}.pdf")
                PdfDirect.ecrire(vue.createPrintDocumentAdapter(doc.name), attributs, tmp) { ok ->
                    js("atelier.finImpression()")
                    if (ok && tmp.length() > 0) recevoir("pdf|", tmp)
                    else { Nav.busy.value = null; com.thousandlabs.allblue.pdf.PrintHelper.printWebView(context, vue, doc.file.nameWithoutExtension) }
                }
            }
        }
    }

    fun message(type: String, texte: String, f: File?) {
        when (type) {
            "charge" -> {
                pret = true
                Regex("\"pages\":(\\d+)").find(texte)?.groupValues?.get(1)?.toIntOrNull()?.let { pages = it }
                if (!edition) web?.let { vue -> vue.postDelayed({ Vignettes.capturer(vue, doc.file) }, 1300); vue.postDelayed({ if (!edition && !presente) Vignettes.capturer(vue, doc.file) }, 4500) }
            }
            "modifie" -> dirty = texte == "1"
            "page" -> {
                page = texte.substringBefore('/').toIntOrNull() ?: 1; pages = texte.substringAfter('/').toIntOrNull() ?: pages
                Prefs.setLastPage(chemin, page - 1)
            }
            "quitter" -> presente = false
            "commande" -> when {
                texte.contains("save", true) -> enregistrer(texte.contains("as", true))
                texte.contains("export", true) || texte.contains("print", true) -> exporterPdf()
                texte.contains("share", true) -> Files.share(context, listOf(doc.file))
            }
            "fichier" -> f?.let { recevoir(texte, it) }
            "erreur" -> {
                Nav.busy.value = null
                android.util.Log.w("Atelier", texte)
                if (texte.startsWith("!")) Files.toast(context, "Cette action n'a pas abouti.")
                else if (!pret) {
                    // l'affichage de secours lit le document autrement
                    if (doc.name.substringAfterLast('.').lowercase() in setOf("docx", "xlsx", "pptx", "docm", "xlsm", "pptm", "ppsx", "dotx")) { enPanne = true; secours = true }
                    else { Files.toast(context, "Ce fichier n'a pas pu être lu."); Files.openWithOther(context, doc.file); Nav.pop() }
                }
            }
        }
    }

    // ---------- Choix d'une image à insérer ----------
    var attente by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val choix = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        attente?.onReceiveValue(if (u != null) arrayOf(u) else null); attente = null
    }

    val accentHex = String.format("%06x", Accent.toArgb() and 0xFFFFFF)
    val fond = ViewerBg.toArgb()

    Column(Modifier.fillMaxSize().background(if (presente) Color.Black else BarBg)) {
        if (!presente) Row(
            Modifier.fillMaxWidth().background(BarBg).statusBarsPadding().height(56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (edition) {
                IconButton(onClick = { sortir { if (dirty && !diapos) Nav.reopen(doc) else lire() } }) { Icon(Icons.Outlined.Close, "Terminer", tint = TextMain) }
                Column(Modifier.weight(1f)) {
                    Text(doc.name, color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                    Text(if (dirty) "Non enregistré" else "Modification", color = if (dirty) Accent else TextDim, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = { js("atelier.annuler()") }) { Icon(Icons.AutoMirrored.Outlined.Undo, "Annuler", tint = TextMain) }
                IconButton(onClick = { js("atelier.retablir()") }) { Icon(Icons.AutoMirrored.Outlined.Redo, "Rétablir", tint = TextMain) }
                Box(Modifier.padding(end = 6.dp)) {
                    Button(onClick = { menuEnregistrer = true }, enabled = pret, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp)) { Text("Enregistrer") }
                    DropdownMenu(expanded = menuEnregistrer, onDismissRequest = { menuEnregistrer = false }) {
                        if (extensionSortie(doc) == doc.name.substringAfterLast('.', "").lowercase()) {
                            DropdownMenuItem(text = { Text("Enregistrer dans ce fichier") }, onClick = { menuEnregistrer = false; enregistrer(false) })
                            DropdownMenuItem(text = { Text("Enregistrer une copie") }, onClick = { menuEnregistrer = false; enregistrer(true) })
                        } else DropdownMenuItem(text = { Text("Enregistrer en .${extensionSortie(doc)}") }, onClick = { menuEnregistrer = false; enregistrer(true) })
                    }
                }
            } else if (recherche) {
                IconButton(onClick = { recherche = false; mot = ""; trouves = ""; js("atelier.chercher('',0)") }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Fermer la recherche", tint = TextMain) }
                fun lancer(pas: Int) = js("atelier.chercher(${org.json.JSONObject.quote(mot)},$pas)") { trouves = if (it == "null") "" else it }
                TextField(
                    value = mot, onValueChange = { mot = it; lancer(1) }, singleLine = true, placeholder = { Text("Rechercher") }, modifier = Modifier.weight(1f),
                    colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
                )
                Text(trouves, color = TextDim, style = MaterialTheme.typography.bodySmall)
                IconButton(onClick = { lancer(-1) }) { Icon(Icons.Outlined.KeyboardArrowUp, "Précédent", tint = TextMain) }
                IconButton(onClick = { lancer(1) }) { Icon(Icons.Outlined.KeyboardArrowDown, "Suivant", tint = TextMain) }
            } else {
                IconButton(onClick = { Nav.pop() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Retour", tint = TextMain) }
                Column(Modifier.weight(1f)) {
                    Text(doc.name, color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                    val unite = if (diapos) "Diapo" else "Page"
                    Text(if (pages > 0 && doc.type != DocType.EXCEL) "$unite ${page.coerceIn(1, pages)} sur $pages" else doc.type.label,
                        color = TextDim, style = MaterialTheme.typography.bodySmall)
                }
                if (diapos) IconButton(onClick = { presente = true }, enabled = pret) { Icon(Icons.Outlined.Slideshow, "Présenter", tint = TextMain) }
                IconButton(onClick = { if (diapos) recherche = true else js("atelier.chercher()") }, enabled = pret) { Icon(Icons.Outlined.Search, "Rechercher", tint = TextMain) }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "Plus", tint = TextMain) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        @Composable fun Ligne(icone: androidx.compose.ui.graphics.vector.ImageVector, texte: String, faire: () -> Unit) =
                            DropdownMenuItem(text = { Text(texte) }, leadingIcon = { Icon(icone, null) }, onClick = { menu = false; faire() })
                        Ligne(Icons.Outlined.PictureAsPdf, "Convertir en PDF") { exporterPdf() }
                        Ligne(Icons.Outlined.Share, "Envoyer") { Files.share(context, listOf(doc.file)) }
                        Ligne(if (isFav) Icons.Outlined.Star else Icons.Outlined.StarBorder, if (isFav) "Retirer des favoris" else "Ajouter aux favoris") { Prefs.toggleFavorite(chemin) }
                        HorizontalDivider()
                        if (doc.name.endsWith(".docx", true)) Ligne(Icons.Outlined.AutoStories, "Lecture confort (texte adapté à l'écran)") { secours = true }
                        Ligne(if (nuit) Icons.Outlined.LightMode else Icons.Outlined.DarkMode, if (nuit) "Fond clair" else "Fond sombre") { nuit = !nuit; pret = false; tour++ }
                        Ligne(Icons.Outlined.OpenInNew, "Ouvrir avec une autre appli") { Files.openWithOther(context, doc.file) }
                    }
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth().background(ViewerBg).then(if (presente) Modifier else Modifier.navigationBarsPadding().imePadding())) {
            key(tour) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            // sans taille imposée, Android calcule une page de hauteur nulle
                            layoutParams = android.view.ViewGroup.LayoutParams(-1, -1)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.useWideViewPort = true
                            settings.textZoom = 100
                            setBackgroundColor(fond)
                            addJavascriptInterface(Pont(context, ::message), "AllBlue")
                            webChromeClient = object : WebChromeClient() {
                                override fun onShowFileChooser(v: WebView?, cb: ValueCallback<Array<Uri>>?, p: FileChooserParams?): Boolean {
                                    attente?.onReceiveValue(null); attente = cb
                                    choix.launch(p?.acceptTypes?.firstOrNull { it.contains('/') } ?: "image/*")
                                    return true
                                }
                                override fun onConsoleMessage(m: ConsoleMessage): Boolean { android.util.Log.i("Atelier", m.message()); return true }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                                    val vide = WebResourceResponse("text/plain", "utf-8", 404, "Absent", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                                    val u = request.url
                                    // aucune connexion : tout ce qui n'est pas l'atelier est refusé
                                    if (u.host != "allblue.local") return vide
                                    val nom = u.path.orEmpty().trimStart('/')
                                    return runCatching {
                                        if (nom == "doc") WebResourceResponse("application/octet-stream", null, doc.file.inputStream())
                                        else WebResourceResponse(typeMime(nom), "utf-8", ctx.assets.open("atelier/$nom"))
                                    }.getOrDefault(vide).apply { responseHeaders = mapOf("Cache-Control" to if (nom == "doc") "no-store" else "max-age=86400") }
                                }
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                    val u = request.url
                                    if (u.host == "allblue.local") return false
                                    if (u.scheme == "http" || u.scheme == "https" || u.scheme == "mailto" || u.scheme == "tel") runCatching {
                                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, u).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                    return true
                                }
                                override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                                    Nav.busy.value = null
                                    Files.toast(context, "Document trop lourd pour le téléphone : affichage simplifié.")
                                    enPanne = true; secours = true
                                    return true
                                }
                            }
                            web = this
                            val module = when (doc.type) { DocType.WORD -> "word"; DocType.EXCEL -> "excel"; else -> if (edition) "powerpoint" else "diapos" }
                            loadUrl(
                                Uri.parse("$ORIGINE/index.html").buildUpon().appendQueryParameter("m", module)
                                    .appendQueryParameter("lecture", if (edition) "0" else "1").appendQueryParameter("nuit", if (nuit) "1" else "0")
                                    .appendQueryParameter("accent", accentHex).appendQueryParameter("nom", doc.name)
                                    .appendQueryParameter("page", (page - 1).coerceAtLeast(0).toString()).build().toString()
                            )
                        }
                    },
                    onRelease = { it.stopLoading(); it.destroy() }
                )
            }
            if (!pret) Column(Modifier.fillMaxSize().background(ViewerBg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
                CircularProgressIndicator(Modifier.size(34.dp), strokeWidth = 3.dp)
                Spacer(Modifier.height(14.dp))
                Text(if (edition) "Ouverture de l'éditeur…" else "Ouverture…", color = TextDim)
            }
            if (pret && !edition && !presente && !recherche) ExtendedFloatingActionButton(
                onClick = { modifier() },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = if (doc.type == DocType.EXCEL) 72.dp else 18.dp),
                containerColor = Accent, contentColor = LocalPalette.current.onAccent, shape = RoundedCornerShape(18.dp),
                icon = { Icon(Icons.Outlined.Edit, "Modifier") }, text = { Text("Modifier") }
            )
        }
    }

    quitter?.let { action ->
        ConfirmDialog(
            title = "Quitter sans enregistrer ?", message = "Vos dernières modifications seront perdues.", confirm = "Quitter",
            onDismiss = { quitter = null }, onConfirm = { quitter = null; action() }
        )
    }
}
