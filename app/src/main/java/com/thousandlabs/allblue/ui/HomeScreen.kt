package com.thousandlabs.allblue.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.ViewModule
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.thousandlabs.allblue.BuildConfig
import com.thousandlabs.allblue.Nav
import com.thousandlabs.allblue.Screen
import com.thousandlabs.allblue.data.Doc
import com.thousandlabs.allblue.data.DocType
import com.thousandlabs.allblue.data.Feature
import com.thousandlabs.allblue.data.Files
import com.thousandlabs.allblue.data.Prefs
import com.thousandlabs.allblue.data.isListedDocument
import com.thousandlabs.allblue.data.typeOf
import com.thousandlabs.allblue.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class Tab(val label: String, val icon: ImageVector) {
    RECENT("Accueil", Icons.Outlined.Home),
    BROWSE("Fichiers", Icons.Outlined.FolderOpen),
    TOOLS("Outils", Icons.Outlined.Widgets),
    SETTINGS("Réglages", Icons.Outlined.Settings)
}

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(Tab.RECENT) }
    var access by remember { mutableStateOf(Files.hasAllFilesAccess()) }
    var searchOpen by remember { mutableStateOf(false) }

    // Revérifie l'autorisation quand on revient des réglages d'Android
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) access = Files.hasAllFilesAccess() }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        Nav.busy.value = "Ouverture…"
        Thread {
            val d = runCatching { Files.docFromUri(context, uri) }.getOrNull()
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                Nav.busy.value = null
                if (d != null) Nav.open(d) else Files.toast(context, "Impossible d'ouvrir ce fichier.")
            }
        }.start()
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (tab == Tab.RECENT) "All Blue" else tab.label, style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold, color = TextMain, modifier = Modifier.weight(1f).padding(start = 4.dp))
                if (tab == Tab.BROWSE || tab == Tab.TOOLS) IconButton(onClick = { searchOpen = true }) { Icon(Icons.Outlined.Search, "Rechercher", tint = TextMain) }
                IconButton(onClick = { picker.launch(arrayOf("*/*")) }) { Icon(Icons.Outlined.FolderOpen, "Ouvrir un fichier", tint = TextMain) }
            }
            if (tab == Tab.RECENT) Row(
                Modifier.fillMaxWidth().padding(top = 8.dp).height(50.dp).clip(RoundedCornerShape(25.dp)).background(Surface2)
                    .clickable { searchOpen = true }.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Search, null, tint = TextDim)
                Spacer(Modifier.width(12.dp))
                Text("Rechercher dans vos documents", color = TextDim)
            }
        }

        if (!access) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    .background(Surface2, RoundedCornerShape(16.dp)).padding(16.dp)
            ) {
                Text("Autoriser l'accès aux fichiers", fontWeight = FontWeight.SemiBold, color = TextMain)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Nécessaire pour parcourir vos dossiers, retrouver les documents WhatsApp, chercher dans tous vos fichiers " +
                        "et enregistrer les modifications à côté de l'original. Rien ne quitte votre téléphone.",
                    color = TextDim, style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(10.dp))
                Button(onClick = { context.startActivity(Files.allFilesAccessIntent(context)) }) { Text("Autoriser") }
            }
        }

        UpdateBanner()

        Box(Modifier.weight(1f)) {
            when (tab) {
                Tab.RECENT -> AccueilTab(onParcourir = { tab = Tab.BROWSE })
                Tab.BROWSE -> BrowseTab(access)
                Tab.TOOLS -> ToolsTab()
                Tab.SETTINGS -> SettingsTab()
            }
        }

        NavigationBar(containerColor = Surface1, tonalElevation = 0.dp) {
            Tab.entries.forEach { t ->
                NavigationBarItem(
                    selected = tab == t,
                    onClick = { tab = t },
                    icon = { Icon(t.icon, t.label) },
                    label = { Text(t.label) },
                    colors = NavigationBarItemDefaults.colors(indicatorColor = Accent.copy(alpha = 0.18f), selectedIconColor = Accent, selectedTextColor = Accent,
                        unselectedIconColor = TextDim, unselectedTextColor = TextDim)
                )
            }
        }
    }

    if (searchOpen) SearchOverlay(onClose = { searchOpen = false })
}

// ---------------------------------------------------------------------------
// Parcourir
// ---------------------------------------------------------------------------

@Composable
private fun BrowseTab(access: Boolean) {
    var dir by remember { mutableStateOf<File?>(null) }
    var allDocs by remember { mutableStateOf(false) }
    BackHandler(enabled = dir != null || allDocs) {
        if (allDocs) allDocs = false
        else dir = dir?.parentFile?.takeIf { it.absolutePath.startsWith(Files.root.absolutePath) && dir != Files.root }
    }
    if (!access) {
        EmptyState("Accès aux fichiers nécessaire", "Autorisez l'accès en haut de l'écran pour parcourir vos dossiers.", Icons.Outlined.Storage)
        return
    }
    when {
        allDocs -> AllDocuments(onBack = { allDocs = false })
        dir == null -> {
            val wa = remember { Files.whatsappFolders() }
            LazyColumn {
                item { SectionTitle("Raccourcis") }
                if (Feature.WHATSAPP.enabled) {
                    if (wa.isEmpty()) item { Place(Icons.Outlined.Chat, "Documents WhatsApp", "Aucun dossier WhatsApp trouvé") {} }
                    else items(wa) { f -> Place(Icons.Outlined.Chat, if (f.absolutePath.contains("Business")) "Documents WhatsApp Business" else "Documents WhatsApp", "Fichiers reçus sur WhatsApp") { dir = f } }
                }
                item { Place(Icons.Outlined.AutoFixHigh, "Tous mes documents", "PDF, Word, Excel, PowerPoint… de tout le téléphone") { allDocs = true } }
                item { Place(Icons.Outlined.Download, "Téléchargements", Files.downloads().absolutePath) { dir = Files.downloads() } }
                item { Place(Icons.Outlined.Folder, "Documents", Files.documents().absolutePath) { dir = Files.documents() } }
                item { Place(Icons.Outlined.Storage, "Stockage interne", "Tout le téléphone") { dir = Files.root } }
            }
        }
        else -> FolderView(dir!!, onOpenDir = { dir = it }, onUp = {
            dir = dir!!.parentFile?.takeIf { dir != Files.root && it.absolutePath.startsWith(Files.root.absolutePath) }
        })
    }
}

@Composable
private fun Place(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(42.dp).background(Accent.copy(alpha = 0.14f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Accent)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextMain, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, color = TextDim, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Outlined.ChevronRight, null, tint = TextDim)
    }
}

@Composable
private fun FolderView(dir: File, onOpenDir: (File) -> Unit, onUp: () -> Unit) {
    var entries by remember(dir) { mutableStateOf<List<File>?>(null) }
    val prefs by Prefs.version.collectAsState()
    val signal by Changements.version.collectAsState()
    LaunchedEffect(dir, prefs, signal) { entries = withContext(Dispatchers.IO) { trier(Files.listFolder(dir)) } }
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onUp) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Dossier parent", tint = TextMain) }
            Text(
                dir.absolutePath.removePrefix(Files.root.absolutePath).ifEmpty { "Stockage interne" }.trimStart('/'),
                color = TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f)
            )
            BoutonTri()
        }
        val e = entries
        when {
            e == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            e.isEmpty() -> EmptyState("Dossier vide", "Aucun document lisible ici.", Icons.Outlined.FolderOpen)
            else -> LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(e, key = { it.absolutePath }) { f ->
                    if (f.isDirectory) Place(Icons.Outlined.Folder, f.name, "${f.listFiles()?.size ?: 0} éléments") { onOpenDir(f) }
                    else DocRow(f)
                }
            }
        }
    }
}

@Composable
private fun AllDocuments(onBack: () -> Unit) {
    var docs by remember { mutableStateOf<List<File>?>(null) }
    var filter by remember { mutableStateOf<DocType?>(null) }
    val signal by Changements.version.collectAsState()
    val prefs by Prefs.version.collectAsState()
    LaunchedEffect(signal, prefs) { docs = withContext(Dispatchers.IO) { trier(Files.walkDocuments()) } }
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Retour", tint = TextMain) }
            Text("Tous mes documents" + (docs?.let { " (${it.size})" } ?: ""), color = TextMain, modifier = Modifier.weight(1f))
            BoutonTri()
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("Tout") })
            listOf(DocType.PDF, DocType.WORD, DocType.EXCEL, DocType.POWERPOINT, DocType.EPUB, DocType.TEXT).forEach { t ->
                FilterChip(selected = filter == t, onClick = { filter = t }, label = { Text(t.label) })
            }
        }
        val d = docs
        if (d == null) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Recherche dans tout le téléphone…", color = TextDim)
            }
        } else {
            val shown = if (filter == null) d else d.filter { typeOf(it.name) == filter }
            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(shown, key = { it.absolutePath }) { f -> DocRow(f, subtitle = "${Files.sizeLabel(f.length())} · ${f.parentFile?.name ?: ""}") }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Recherche (nom et contenu)
// ---------------------------------------------------------------------------

@Composable
private fun SearchOverlay(onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var inContent by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Pair<File, String?>>>(emptyList()) }
    var running by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var all by remember { mutableStateOf<List<File>?>(null) }
    BackHandler { onClose() }
    LaunchedEffect(Unit) { all = withContext(Dispatchers.IO) { if (Files.hasAllFilesAccess()) Files.walkDocuments() else emptyList() } }

    fun doSearch() {
        val q = query.trim()
        val files = all ?: return
        if (q.length < 2) { results = emptyList(); return }
        val byName = files.filter { it.name.contains(q, ignoreCase = true) }.map { it to null as String? }
        results = byName
        if (!inContent) return
        running = true
        scope.launch {
            val found = withContext(Dispatchers.IO) {
                ContentSearch.search(files, q) { i, n -> progress = "Lecture des documents… $i sur $n" }
            }
            results = byName + found.filter { f -> byName.none { it.first == f.first } }
            running = false; progress = ""
        }
    }

    Column(Modifier.fillMaxSize().background(Night)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Retour", tint = TextMain) }
            OutlinedTextField(
                value = query, onValueChange = { query = it; if (!inContent) doSearch() },
                placeholder = { Text("Nom du fichier ou mot") }, singleLine = true, modifier = Modifier.weight(1f),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { doSearch() }),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = ""; results = emptyList() }) { Icon(Icons.Outlined.Close, "Effacer") } }
            )
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Chercher aussi dans le contenu", color = TextMain)
                Text("PDF, Word, PowerPoint et textes. Plus lent.", color = TextDim, style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = inContent, onCheckedChange = { inContent = it; if (it) doSearch() })
        }
        if (inContent) TextButton(onClick = { doSearch() }, modifier = Modifier.padding(start = 12.dp), enabled = !running) { Text("Lancer la recherche") }
        if (all == null || running) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
            if (progress.isNotEmpty()) Text(progress, color = TextDim, modifier = Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall)
        }
        HorizontalDivider(Modifier.padding(top = 8.dp))
        if (query.trim().length >= 2 && results.isEmpty() && !running && all != null) {
            EmptyState("Aucun résultat", if (inContent) "Aucun document ne contient ce mot." else "Activez la recherche dans le contenu pour chercher à l'intérieur des documents.", Icons.Outlined.Search)
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            items(results, key = { it.first.absolutePath }) { (f, snippet) ->
                DocRow(f, subtitle = snippet ?: f.parentFile?.name)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Outils
// ---------------------------------------------------------------------------

@Composable
private fun ToolsTab() {
    val context = LocalContext.current
    val pickPdfs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        Nav.busy.value = "Préparation…"
        Thread {
            val files = uris.mapNotNull { runCatching { Files.docFromUri(context, it, "application/pdf").file }.getOrNull() }
            android.os.Handler(android.os.Looper.getMainLooper()).post { Nav.busy.value = null; Nav.push(Screen.Merge(files)) }
        }.start()
    }
    val pickImages = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(60)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        Nav.busy.value = "Préparation…"
        Thread {
            val files = uris.mapNotNull { runCatching { Files.docFromUri(context, it, "image/jpeg").file }.getOrNull() }
            android.os.Handler(android.os.Looper.getMainLooper()).post { Nav.busy.value = null; Nav.push(Screen.ImagesToPdf(files)) }
        }.start()
    }
    // Scanner de documents : bords détectés, recadrage, filtres, plusieurs pages, puis PDF enregistré et ouvert
    val scanLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode != android.app.Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult.fromActivityResultIntent(r.data)?.pdf?.uri
            ?: return@rememberLauncherForActivityResult
        val out = File(Files.outputFolder(), "Scan ${java.text.SimpleDateFormat("yyyy-MM-dd HH-mm-ss", java.util.Locale.FRANCE).format(java.util.Date())}.pdf")
        val ok = runCatching {
            context.contentResolver.openInputStream(uri)!!.use { input -> out.outputStream().use { input.copyTo(it) } }
        }.isSuccess
        if (ok) {
            Files.toast(context, "Scan enregistré dans Documents/All Blue")
            Nav.open(Doc(out, out.name))
        } else Files.toast(context, "Le scan n'a pas pu être enregistré.")
    }
    fun lancerScanner() {
        val activite = context as? android.app.Activity ?: return
        val options = com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(60)
            .setResultFormats(com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
            .setScannerMode(com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        com.google.mlkit.vision.documentscanner.GmsDocumentScanning.getClient(options).getStartScanIntent(activite)
            .addOnSuccessListener { scanLauncher.launch(androidx.activity.result.IntentSenderRequest.Builder(it).build()) }
            .addOnFailureListener { Files.toast(context, "Scanner indisponible : les services Google du téléphone sont nécessaires (connexion requise la première fois).") }
    }
    var showDuplicates by remember { mutableStateOf(false) }
    var action by remember { mutableStateOf<((Doc) -> Unit)?>(null) }
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val suite = action; action = null
        if (uri == null || suite == null) return@rememberLauncherForActivityResult
        Nav.busy.value = "Ouverture…"
        Thread {
            val d = runCatching { Files.docFromUri(context, uri, "application/pdf") }.getOrNull()
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                Nav.busy.value = null
                if (d != null) { Nav.open(d); suite(d) } else Files.toast(context, "Impossible d'ouvrir ce fichier.")
            }
        }.start()
    }
    fun surPdf(suite: (Doc) -> Unit) { action = suite; pickPdf.launch(arrayOf("application/pdf")) }
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item { SectionTitle("Nouveau document") }
        item { NouveauDocument() }
        item { SectionTitle("Modifier un PDF") }
        item { Place(Icons.Outlined.Draw, "Annoter, signer, corriger", "Écrire, surligner, corriger un texte, ajouter une image") { surPdf { Nav.push(Screen.Annotate(it, 0)) } } }
        item { Place(Icons.Outlined.ViewModule, "Organiser les pages", "Déplacer, pivoter, supprimer ou extraire des pages") { surPdf { Nav.push(Screen.PageTools(it)) } } }
        item { SectionTitle("Assembler") }
        item { Place(Icons.Outlined.DocumentScanner, "Scanner un document", "Bords détectés, recadrage et netteté automatiques, plusieurs pages") { lancerScanner() } }
        item { Place(Icons.Outlined.MergeType, "Fusionner des PDF", "Assembler plusieurs PDF en un seul") { pickPdfs.launch(arrayOf("application/pdf")) } }
        item {
            Place(Icons.Outlined.Image, "Photos en PDF", "Vos photos ou captures en un seul PDF") {
                pickImages.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
        item { SectionTitle("Ranger") }
        item { Place(Icons.Outlined.ContentCopy, "Trouver les doublons", "Les fichiers reçus plusieurs fois") { showDuplicates = true } }
        item { Place(Icons.Outlined.History, "Copies de secours", "Les versions d'origine avant modification") { Nav.push(Screen.Backups) } }
    }
    if (showDuplicates) DuplicatesOverlay(onClose = { showDuplicates = false })
}

@Composable
private fun DuplicatesOverlay(onClose: () -> Unit) {
    var groups by remember { mutableStateOf<List<List<File>>?>(null) }
    BackHandler { onClose() }
    LaunchedEffect(Unit) { groups = withContext(Dispatchers.IO) { if (Files.hasAllFilesAccess()) Duplicates.find(Files.walkDocuments(20000)) else emptyList() } }
    Column(Modifier.fillMaxSize().background(Night)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Retour", tint = TextMain) }
            Text("Doublons", color = TextMain, style = MaterialTheme.typography.titleMedium)
        }
        val g = groups
        when {
            g == null -> Column(Modifier.fillMaxWidth().padding(24.dp)) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Comparaison des fichiers…", color = TextDim) }
            g.isEmpty() -> EmptyState("Aucun doublon", "Chaque document n'existe qu'une fois.", Icons.Outlined.ContentCopy)
            else -> {
                val wasted = g.sumOf { grp -> grp.drop(1).sumOf { it.length() } }
                Text("${g.size} groupes · ${Files.sizeLabel(wasted)} récupérables. Touchez les trois points d'une copie pour la supprimer.",
                    color = TextDim, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall)
                LazyColumn {
                    items(g) { grp ->
                        Column(Modifier.padding(vertical = 6.dp)) {
                            Text("${grp.size} copies · ${Files.sizeLabel(grp[0].length())}", color = Accent, modifier = Modifier.padding(horizontal = 20.dp), fontSize = 12.sp)
                            grp.forEach { f -> DocRow(f, subtitle = f.parent?.removePrefix(Files.root.absolutePath)) }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Réglages
// ---------------------------------------------------------------------------

@Composable
private fun SettingsTab() {
    val context = LocalContext.current
    val version by Prefs.version.collectAsState()
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item { SectionTitle("Apparence") }
        item { AppearanceSettings(version) }
        item { SectionTitle("Lecteur par défaut") }
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                Text(
                    "Pour qu'All Blue ouvre automatiquement vos fichiers : ouvrez un PDF depuis WhatsApp ou vos fichiers, " +
                        "choisissez All Blue puis « Toujours ». Faites de même une fois pour Word, Excel et PowerPoint.",
                    color = TextDim, style = MaterialTheme.typography.bodyMedium
                )
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
                        .onFailure { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                }) { Text("Ouvrir les applis par défaut d'Android") }
            }
        }
        item { SectionTitle("Comment faire") }
        GUIDE.forEach { (q, a) ->
            item(key = "guide-$q") {
                var open by remember { mutableStateOf(false) }
                Column(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(q, color = TextMain, modifier = Modifier.weight(1f))
                        Icon(Icons.Outlined.ChevronRight, null, tint = TextDim,
                            modifier = Modifier.graphicsLayer { rotationZ = if (open) 90f else 0f })
                    }
                    if (open) Text(a, color = TextDim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        item { SectionTitle("Fonctions") }
        Feature.entries.forEach { f ->
            item(key = f.key + version) {
                Row(Modifier.fillMaxWidth().clickable { Prefs.putBool(f.key, !f.enabled) }.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(f.label, color = TextMain)
                        Text(f.description, color = TextDim, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = f.enabled, onCheckedChange = { Prefs.putBool(f.key, it) })
                }
            }
        }
        item { SectionTitle("Lecture à voix haute") }
        item {
            var rate by remember { mutableStateOf(Prefs.getFloat("tts_rate", 1f)) }
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("Vitesse : ${String.format(java.util.Locale.FRANCE, "%.1f", rate)}×", color = TextMain)
                Slider(value = rate, onValueChange = { rate = it }, onValueChangeFinished = { Prefs.putFloat("tts_rate", rate) }, valueRange = 0.6f..2f)
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }) { Text("Choisir ou installer une voix française") }
            }
        }
        item { SectionTitle("Historique") }
        item {
            TextButton(onClick = { Prefs.clearRecents(); Files.toast(context, "Liste des récents effacée") }, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text("Effacer la liste des récents")
            }
        }
        item { SectionTitle("Mises à jour") }
        item { UpdateSettings() }
        item { SectionTitle("À propos") }
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                Text("All Blue ${BuildConfig.VERSION_NAME}", color = TextMain)
                Text("Une appli Thousand Labs. Sans publicité, sans compte, tout reste sur votre téléphone.", color = TextDim, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }) { Text("Page officielle sur GitHub") }
            }
        }
    }
}

const val REPO_URL = "https://github.com/ThousandLabs/All-Blue"

@Composable
private fun AppearanceSettings(version: Int) {
    val theme = remember(version) { appTheme() }
    val accent = remember(version) { accentIndex() }
    val iconMode = remember(version) { com.thousandlabs.allblue.data.IconSwitcher.mode() }
    val dark = LocalPalette.current.dark
    Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
        Text("Thème", color = TextMain)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTheme.entries.forEach { t ->
                FilterChip(selected = t == theme, onClick = { Prefs.putInt("app_theme", t.ordinal) }, label = { Text(t.label) })
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Couleur principale : ${ACCENTS[accent].first}", color = TextMain)
        Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ACCENTS.forEachIndexed { i, (name, light, darkC) ->
                val c = if (dark) darkC else light
                Box(
                    Modifier.size(38.dp).background(c, androidx.compose.foundation.shape.CircleShape)
                        .then(if (i == accent) Modifier.border(3.dp, TextMain, androidx.compose.foundation.shape.CircleShape) else Modifier)
                        .clickable { Prefs.putInt("accent", i) },
                    contentAlignment = Alignment.Center
                ) {
                    if (i == accent) Icon(Icons.Outlined.Check, name, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Icône de l'appli", color = TextMain)
        Text(
            "Changeante : la bouteille le matin, la barre l'après-midi, le voilier le soir et le poisson la nuit. " +
                "L'icône change toute seule à l'heure de chaque tranche (6 h, 12 h, 18 h, 21 h), même sans ouvrir l'appli et après un redémarrage, " +
                "et jamais pendant que vous l'utilisez.",
            color = TextDim, style = MaterialTheme.typography.bodySmall
        )
        IconReliability()
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconChoice(selected = iconMode < 0, label = "Changeante", onClick = { com.thousandlabs.allblue.data.IconSwitcher.setMode(-1) }) {
                Box(Modifier.size(56.dp).background(Surface2, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Schedule, null, tint = Accent, modifier = Modifier.size(28.dp))
                }
            }
            com.thousandlabs.allblue.data.AppIcon.entries.forEachIndexed { i, ic ->
                IconChoice(selected = iconMode == i, label = ic.moment, onClick = { com.thousandlabs.allblue.data.IconSwitcher.setMode(i) }) {
                    androidx.compose.foundation.Image(
                        androidx.compose.ui.res.painterResource(ICON_RES[i]), ic.label,
                        Modifier.size(56.dp).clip(RoundedCornerShape(16.dp))
                    )
                }
            }
        }
    }
}

/**
 * Sur les téléphones Tecno, Infinix et itel, le gestionnaire de batterie (Phone Master) bloque
 * les réveils des applis : sans autorisation, l'icône ne change qu'en ouvrant l'appli.
 */
@Composable
private fun IconReliability() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val pm = ctx.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
    var free by remember { androidx.compose.runtime.mutableStateOf(runCatching { pm.isIgnoringBatteryOptimizations(ctx.packageName) }.getOrDefault(true)) }
    Text(
        if (free) "All Blue peut se réveiller en arrière-plan : l'icône changera à l'heure."
        else "Le téléphone limite All Blue en arrière-plan : l'icône risque de ne changer qu'à l'ouverture. Autorisez-la ci-dessous.",
        color = TextDim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)
    )
    if (!free) androidx.compose.material3.OutlinedButton(onClick = {
        runCatching {
            ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:" + ctx.packageName)))
        }.onFailure { runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
        free = true
    }, modifier = Modifier.padding(top = 6.dp)) { Text("Autoriser en arrière-plan") }
    androidx.compose.material3.OutlinedButton(onClick = {
        runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + ctx.packageName))) }
    }, modifier = Modifier.padding(top = 4.dp)) { Text("Ouvrir les réglages d'All Blue") }
    Text(
        "Sur un téléphone Tecno : activez aussi le démarrage automatique d'All Blue (Phone Master › Gestion du démarrage automatique) et réglez la batterie sur « Pas de restriction ». Évitez de « nettoyer » All Blue avec Phone Master : cela annule ses réveils jusqu'à la prochaine ouverture.",
        color = TextDim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)
    )
}

private val ICON_RES = listOf(
    com.thousandlabs.allblue.R.drawable.icon_a, com.thousandlabs.allblue.R.drawable.icon_b,
    com.thousandlabs.allblue.R.drawable.icon_c, com.thousandlabs.allblue.R.drawable.icon_d
)

@Composable
private fun IconChoice(selected: Boolean, label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier.clickable(onClick = onClick)
            .then(if (selected) Modifier.border(2.dp, Accent, RoundedCornerShape(18.dp)) else Modifier)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
        Spacer(Modifier.height(4.dp))
        Text(label, color = if (selected) Accent else TextDim, fontSize = 11.sp)
    }
}

/** Guide intégré : questions fréquentes et réponses. */
private val GUIDE = listOf(
    "Commander All Blue avec Atlas" to "Si l'assistant Atlas est installé, dites-lui par exemple « va sur All Blue, trouve-moi le document Introduction au marketing », « lis-le à voix haute », « va à la page 12 », « cherche le mot segmentation » ou « projette-le au tableau ». Atlas ne voit que le nom des documents, jamais leur contenu. Pour l'interdire : Réglages > Obéir à Atlas.",
    "Zoomer sur une page" to "Écartez deux doigts, ou touchez deux fois l'endroit à agrandir. Touchez deux fois à nouveau pour revenir.",
    "Aller directement à une page" to "Faites glisser la barre en bas de l'écran, ou touchez « Page x sur y » en haut et tapez le numéro.",
    "Lire plus confortablement" to "Bouton « Texte » : le texte se remet à la largeur de l'écran, et sa taille se règle en bas. Menu (trois points) > Couleur de lecture pour le mode nuit ou sépia.",
    "Écouter un document" to "Bouton « Écouter » : la lecture commence à la page affichée et continue toute seule. Pour changer de voix ou de vitesse : Réglages > Lecture à voix haute.",
    "Écrire, surligner, dessiner, signer sur un PDF" to "Bouton « Modifier » du PDF, puis choisissez l'outil en bas : stylo, surligneur, texte, formes (rectangle, ellipse, trait, flèche), image, signature. « Déplacer » permet de reprendre une annotation, de l'agrandir ou de la supprimer ; la gomme l'efface. Écartez deux doigts pour zoomer. Terminez par « Enregistrer ».",
    "Cacher une information avant d'envoyer" to "Modifier > Masquer, puis tracez un rectangle sur l'information et enregistrez. Elle est supprimée du fichier : la page masquée devient une image, son texte ne peut plus être copié ni retrouvé.",
    "Pivoter, supprimer ou extraire des pages" to "Bouton « Pages » : touchez les pages pour les sélectionner, puis choisissez l'action en bas, et enregistrez.",
    "Rendre un PDF plus léger" to "Menu > Compresser. Une version allégée est créée à côté de l'original, pratique pour WhatsApp.",
    "Envoyer une partie d'un PDF" to "Menu > Envoyer certaines pages, puis tapez par exemple « 1-3, 5 ». Ou Menu > Page actuelle en image.",
    "Présenter un PowerPoint" to "Ouvrez le fichier, puis touchez l'icône de présentation en haut : les diapos passent en plein écran, à l'horizontale. Glissez, ou touchez le bord droit pour avancer et le bord gauche pour reculer. Pour sortir, touchez « Quitter » ou faites retour. En lecture, zoomez à deux doigts.",
    "Transformer un Word, Excel ou PowerPoint en PDF" to "Ouvrez le fichier, menu (trois points) > Convertir en PDF. Le PDF est créé à côté de l'original et s'ouvre tout de suite.",
    "Remplir un formulaire PDF" to "Ouvrez le PDF, menu ⋮ > Remplir le formulaire : chaque champ s'affiche dans une liste. Une copie remplie est créée à côté de l'original. Si le PDF n'a pas de champs, écrivez dessus avec l'outil Texte.",
    "Numéros de page et filigrane" to "Menu ⋮ d'un PDF > Numéroter les pages, ou Ajouter un filigrane (COPIE, CONFIDENTIEL…). Une copie est créée, l'original ne change pas.",
    "Scanner un document papier" to "Onglet Outils > Scanner un document. Cadrez la feuille : les bords sont détectés tout seuls, ajoutez autant de pages que nécessaire, puis validez. Le PDF est rangé dans Documents/All Blue et s'ouvre directement.",
    "Assembler plusieurs PDF ou des photos" to "Onglet Outils > Fusionner des PDF, ou Photos en PDF. Les fichiers créés sont rangés dans Documents/All Blue.",
    "Retrouver un document" to "Loupe en haut de l'accueil : tapez une partie du nom. Activez « Chercher aussi dans le contenu » pour trouver un mot à l'intérieur des documents.",
    "Récupérer l'original après une modification" to "Outils > Copies de secours : l'original y est gardé avant chaque modification. « Restaurer » le recrée dans Documents/All Blue.",
    "Modifier un Excel" to "Touchez « Modifier ». Touchez deux fois une cellule (ou l'icône clavier) pour la remplir. Écrivez à la française : 1 500,25 ou 25/12/2026, et des formules comme =SOMME(A1:A5), =SI(B2>0;B2;0) ou =RECHERCHEV(…). Une fois validée, la formule s'affiche avec son nom anglais (SUM, IF) : c'est la même, et le fichier s'ouvre normalement dans Excel.",
    "Modifier un PowerPoint" to "Touchez « Modifier ». Un appui sélectionne un élément : faites-le glisser pour le déplacer, tirez ses poignées pour l'agrandir. Deux appuis sur un texte pour l'écrire. En bas : Diapositives (ajouter, copier, déplacer), Insérer (texte, image, forme, tableau, graphique), Format (police, couleurs) et Notes.",
    "Créer un document" to "Accueil ou Outils : touchez Word, Excel, Diapos ou Note, donnez un nom et commencez à écrire. Le fichier est rangé dans Documents/All Blue.",
    "Corriger un texte dans un PDF" to "Modifier > Corriger : les lignes modifiables sont colorées. Touchez une ligne, corrigez-la, enregistrez. L'ancien texte est recouvert et le nouveau écrit à la même place, dans une police proche. Pour cacher une information confidentielle, utilisez plutôt Masquer.",
    "Lire un Word sans zoomer" to "Menu du Word > Lecture confort : le texte se met à la largeur de l'écran et sa taille se règle en bas. Retour pour revoir les vraies pages.",
    "Anciens fichiers .doc, .xls et .ppt" to "Ils s'ouvrent comme les autres, ainsi que .rtf, .odt et .ods. À l'enregistrement, une copie est créée au format actuel (.docx, .xlsx ou .pptx) ; l'ancien fichier reste intact.",
    "Renommer, copier ou supprimer un fichier" to "Touchez les trois points d'un document, ou appuyez longuement dessus. Un fichier supprimé garde une copie dans Outils > Copies de secours.",
    "Modifier un Word" to "Ouvrez le fichier et touchez « Modifier ». Écrivez directement dans la page ; la barre du bas donne le gras, les couleurs, les titres, les listes, l'alignement, les images et les tableaux. « Tout » ouvre le ruban complet (Insertion, Mise en page, Révision…). « Enregistrer » remplace le fichier ou crée une copie.",
    "Lire un document scanné" to "Menu > Reconnaître le texte (OCR). Le texte des pages photographiées devient lisible : recherche, mode texte, écoute et conversion en Word fonctionnent ensuite. Choisissez « créer un PDF cherchable » pour une copie où le texte se sélectionne partout.",
    "Récupérer le texte d'une photo" to "Ouvrez l'image puis touchez l'icône de scan en haut : le texte s'affiche, prêt à être copié ou envoyé.",
    "Transformer un PDF en Word" to "Menu > Convertir en Word. Un fichier .docx modifiable est créé à côté du PDF (le texte et les paragraphes sont repris, pas la mise en page exacte).",
    "Changer les couleurs ou l'icône" to "Réglages > Apparence : thème clair, sombre ou comme le téléphone, couleur principale, et icône changeante selon l'heure ou fixe. L'icône change toute seule à l'heure de chaque tranche, même sans ouvrir l'appli et après un redémarrage, jamais pendant l'utilisation ; sur un téléphone Tecno, touchez « Autoriser en arrière-plan » dans cette section et activez le démarrage automatique d'All Blue dans Phone Master. Si son raccourci disparaît de l'écran d'accueil, remettez-le depuis le tiroir d'applis ou choisissez une icône fixe.",
    "Retrouver un document ouvert souvent" to "Onglet Accueil : chaque document n'y apparaît qu'une fois. Quand vous rouvrez un fichier déjà présent, même depuis WhatsApp ou un autre dossier, il remonte simplement en haut de la liste. Pour l'avoir toujours sous la main, ajoutez-le aux favoris (étoile).",
    "Faire d'All Blue le lecteur par défaut" to "Ouvrez un PDF depuis WhatsApp ou vos fichiers, choisissez All Blue, puis « Toujours ». Répétez une fois pour Word, Excel et PowerPoint."
)

@Composable
private fun UpdateSettings() {
    val context = LocalContext.current
    val state by Updater.state.collectAsState()
    var auto by remember { mutableStateOf(Updater.autoEnabled()) }
    Column(Modifier.padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Vérifier automatiquement", color = TextMain, modifier = Modifier.weight(1f))
            Switch(checked = auto, onCheckedChange = { auto = it; Updater.setAutoEnabled(it) })
        }
        val label = when (val s = state) {
            Updater.State.Checking -> "Vérification…"
            Updater.State.UpToDate -> "Vous avez la dernière version."
            is Updater.State.Available -> "Nouvelle version ${s.versionName} disponible."
            is Updater.State.Downloading -> "Téléchargement… ${(s.progress * 100).toInt()} %"
            is Updater.State.Installing -> "Installation…"
            is Updater.State.Error -> s.message
            Updater.State.Idle -> "Version actuelle : ${BuildConfig.VERSION_NAME}"
        }
        Text(label, color = TextDim, style = MaterialTheme.typography.bodySmall)
        Row {
            TextButton(onClick = { Updater.check() }) { Text("Vérifier maintenant") }
            if (state is Updater.State.Available || (state as? Updater.State.Error)?.release != null) {
                TextButton(onClick = {
                    if (!Updater.canInstall(context)) context.startActivity(Updater.installPermissionIntent(context))
                    else Updater.downloadAndInstall(context)
                }) { Text("Installer") }
            }
        }
    }
}

@Composable
private fun UpdateBanner() {
    val context = LocalContext.current
    val state by Updater.state.collectAsState()
    val dismissed by Updater.bannerDismissed.collectAsState()
    val s = state
    if (s !is Updater.State.Available || dismissed) return
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).background(Accent.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Nouvelle version ${s.versionName}", color = TextMain, modifier = Modifier.weight(1f))
        TextButton(onClick = {
            if (!Updater.canInstall(context)) context.startActivity(Updater.installPermissionIntent(context))
            else Updater.downloadAndInstall(context)
        }) { Text("Installer") }
        IconButton(onClick = { Updater.dismissBanner() }) { Icon(Icons.Outlined.Close, "Plus tard", tint = TextDim) }
    }
}

