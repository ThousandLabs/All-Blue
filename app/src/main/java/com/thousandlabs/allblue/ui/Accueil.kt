package com.thousandlabs.allblue.ui

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlaylistRemove
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thousandlabs.allblue.Nav
import com.thousandlabs.allblue.Screen
import com.thousandlabs.allblue.data.Doc
import com.thousandlabs.allblue.data.DocType
import com.thousandlabs.allblue.data.Files
import com.thousandlabs.allblue.data.Prefs
import com.thousandlabs.allblue.data.Vignettes
import com.thousandlabs.allblue.data.typeOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

/** Prévient les listes qu'un fichier a été renommé, copié ou supprimé. */
object Changements { val version = MutableStateFlow(0) }

private val TRIS = listOf("Plus récents", "Nom", "Taille")

/** Trie les documents selon le choix de l'utilisateur ; les dossiers restent devant, par nom. */
fun trier(l: List<File>): List<File> {
    val (dossiers, docs) = l.partition { it.isDirectory }
    return dossiers + when (Prefs.getInt("tri", 0)) {
        1 -> docs.sortedBy { it.name.lowercase() }
        2 -> docs.map { it to it.length() }.sortedByDescending { it.second }.map { it.first }
        else -> docs.map { it to it.lastModified() }.sortedByDescending { it.second }.map { it.first }
    }
}

@Composable
fun BoutonTri() {
    var ouvert by remember { mutableStateOf(false) }
    val v by Prefs.version.collectAsState()
    val choix = remember(v) { Prefs.getInt("tri", 0) }
    Box {
        IconButton(onClick = { ouvert = true }) { Icon(Icons.AutoMirrored.Outlined.Sort, "Trier", tint = TextMain) }
        DropdownMenu(expanded = ouvert, onDismissRequest = { ouvert = false }) {
            TRIS.forEachIndexed { i, t ->
                DropdownMenuItem(text = { Text(t) }, trailingIcon = { if (i == choix) Icon(Icons.Outlined.Check, null, tint = Accent) },
                    onClick = { ouvert = false; Prefs.putInt("tri", i) })
            }
        }
    }
}

@Composable
private fun rememberVignette(f: File): Bitmap? {
    val context = LocalContext.current
    var b by remember(f.absolutePath) { mutableStateOf(Vignettes.enMemoire(f)) }
    LaunchedEffect(f.absolutePath, f.lastModified()) { if (b == null) b = withContext(Dispatchers.IO) { Vignettes.charger(context, f) } }
    return b
}

/** Aperçu de la première page, ou icône du type si le document n'en a pas encore. */
@Composable
private fun Apercu(f: File, modifier: Modifier) {
    val t = typeOf(f.name)
    val b = rememberVignette(f)
    Box(modifier.background(if (b == null) typeColor(t).copy(alpha = 0.12f) else Color.White), contentAlignment = Alignment.Center) {
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
        else Icon(typeIcon(t), null, tint = typeColor(t), modifier = Modifier.size(34.dp))
    }
}

@Composable
private fun Etiquette(t: DocType, modifier: Modifier = Modifier) {
    Text(t.label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
        modifier = modifier.background(typeColor(t), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp))
}

// ---------------------------------------------------------------------------
// Accueil
// ---------------------------------------------------------------------------

private fun periode(time: Long): String {
    val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }
    val jour = 86_400_000L
    return when {
        time >= c.timeInMillis -> "Aujourd'hui"
        time >= c.timeInMillis - jour -> "Hier"
        time >= c.timeInMillis - 6 * jour -> "Cette semaine"
        time >= c.timeInMillis - 30 * jour -> "Ce mois-ci"
        else -> "Plus ancien"
    }
}

@Composable
fun AccueilTab(onParcourir: () -> Unit) {
    val recents by Prefs.recents.collectAsState()
    val favorites by Prefs.favorites.collectAsState()
    val v by Prefs.version.collectAsState()
    val signal by Changements.version.collectAsState()
    val grille = remember(v) { Prefs.getInt("grille", 1) == 1 }
    var type by remember { mutableStateOf<DocType?>(null) }
    var favoris by remember { mutableStateOf(false) }

    val tous = remember(recents, signal) { recents.map { File(it) } }
    val base = remember(tous, favorites, favoris) { if (favoris) favorites.map { File(it) }.sortedBy { it.name.lowercase() } else tous }
    val liste = remember(base, type) { if (type == null) base else base.filter { typeOf(it.name) == type } }
    val presents = remember(base) { base.map { typeOf(it.name) }.distinct().sortedBy { it.ordinal } }
    val dernier = remember(tous, signal) { tous.firstOrNull { it.exists() } }

    LazyVerticalGrid(
        columns = GridCells.Fixed(if (grille) 2 else 1),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(if (grille) 14.dp else 0.dp)
    ) {
        if (dernier != null && !favoris && type == null) item(span = { GridItemSpan(maxLineSpan) }, key = "reprendre") { Reprendre(dernier) }
        item(span = { GridItemSpan(maxLineSpan) }, key = "nouveau") {
            Column(Modifier.padding(top = if (grille) 0.dp else 14.dp)) {
                Text("Créer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = TextMain, modifier = Modifier.padding(start = 4.dp))
                NouveauDocument(marge = 0)
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }, key = "filtres") {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (favoris) "Favoris" else "Récents", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        color = TextMain, modifier = Modifier.weight(1f).padding(start = 4.dp))
                    IconButton(onClick = { Prefs.putInt("grille", if (grille) 0 else 1) }) {
                        Icon(if (grille) Icons.Outlined.ViewAgenda else Icons.Outlined.GridView, if (grille) "Afficher en liste" else "Afficher en grille", tint = TextDim)
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !favoris && type == null, onClick = { favoris = false; type = null }, label = { Text("Tout") })
                    FilterChip(selected = favoris, onClick = { favoris = !favoris; type = null }, label = { Text("Favoris") },
                        leadingIcon = { Icon(Icons.Outlined.StarBorder, null, Modifier.size(16.dp)) })
                    presents.filter { it != DocType.OTHER }.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = if (type == t) null else t }, label = { Text(t.label) })
                    }
                }
            }
        }
        if (liste.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }, key = "vide") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                EmptyState(
                    if (favoris) "Aucun favori" else "Aucun document récent",
                    if (favoris) "Touchez les trois points d'un document, puis l'étoile, pour le retrouver ici." else "Les documents que vous ouvrez apparaîtront ici.",
                    if (favoris) Icons.Outlined.StarBorder else Icons.Outlined.History
                )
                if (!favoris) androidx.compose.material3.Button(onClick = onParcourir) { Text("Parcourir mes fichiers") }
            }
        }
        items(liste.size, key = { "d" + liste[it].absolutePath }) { i ->
            val f = liste[i]
            val retirer: () -> Unit = if (favoris) ({ Prefs.toggleFavorite(f.absolutePath) }) else ({ Prefs.removeRecent(f.absolutePath) })
            if (grille) Carte(f, f.absolutePath in favorites, retirer) else DocRow(f, onRemove = retirer, marge = 0)
        }
    }
}

@Composable
private fun Reprendre(f: File) {
    val page = Prefs.lastPage(f.absolutePath)
    val t = typeOf(f.name)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Accent.copy(alpha = 0.11f)).clickable { Nav.openFile(f) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Apercu(f, Modifier.width(74.dp).height(92.dp).clip(RoundedCornerShape(12.dp)))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Reprendre", color = Accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(f.nameWithoutExtension, color = TextMain, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(t.label + if (page > 0) (if (t == DocType.POWERPOINT) " · diapo ${page + 1}" else " · page ${page + 1}") else " · ${Files.sizeLabel(f.length())}",
                color = TextDim, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = Accent, modifier = Modifier.padding(end = 6.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Carte(f: File, favori: Boolean, retirer: () -> Unit) {
    var actions by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val existe = remember(f) { f.exists() }
    val t = typeOf(f.name)
    Column(
        Modifier.clip(RoundedCornerShape(18.dp)).background(Surface1).border(1.dp, Outline.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .combinedClickable(onLongClick = { actions = true }) { if (f.exists()) Nav.openFile(f) else Files.toast(context, "Ce fichier n'existe plus.") }
    ) {
        Box {
            Apercu(f, Modifier.fillMaxWidth().aspectRatio(1.18f))
            Etiquette(t, Modifier.align(Alignment.BottomStart).padding(8.dp))
            if (favori) Icon(Icons.Outlined.Star, "Favori", tint = Color(0xFFF0B429), modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(20.dp))
        }
        HorizontalDivider(color = Outline.copy(alpha = 0.5f))
        Row(Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(f.nameWithoutExtension, color = if (existe) TextMain else TextDim, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(if (existe) periode(f.lastModified()) + " · " + Files.sizeLabel(f.length()) else "Fichier introuvable", color = TextDim, fontSize = 11.sp, maxLines = 1)
            }
            IconButton(onClick = { actions = true }, modifier = Modifier.size(38.dp)) { Icon(Icons.Outlined.MoreVert, "Actions", tint = TextDim) }
        }
    }
    if (actions) ActionsFichier(f, retirer) { actions = false }
}

/** Ligne d'un document dans une liste. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DocRow(file: File, subtitle: String? = null, onRemove: (() -> Unit)? = null, marge: Int = 16) {
    val favorites by Prefs.favorites.collectAsState()
    var actions by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val existe = remember(file) { file.exists() }
    Row(
        Modifier.fillMaxWidth().combinedClickable(onLongClick = { actions = true }) { if (file.exists()) Nav.openFile(file) else Files.toast(context, "Ce fichier n'existe plus.") }
            .padding(horizontal = marge.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TypeBadge(typeOf(file.name))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(file.name, color = if (existe) TextMain else TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle ?: if (existe) "${Files.sizeLabel(file.length())} · ${Files.dateLabel(file.lastModified())}" else "Fichier introuvable",
                color = TextDim, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (file.absolutePath in favorites) Icon(Icons.Outlined.Star, "Favori", tint = Color(0xFFF0B429), modifier = Modifier.size(20.dp))
        IconButton(onClick = { actions = true }) { Icon(Icons.Outlined.MoreVert, "Actions", tint = TextDim) }
    }
    if (actions) ActionsFichier(file, onRemove) { actions = false }
}

// ---------------------------------------------------------------------------
// Actions sur un fichier
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionsFichier(f: File, retirer: (() -> Unit)?, fermer: () -> Unit) {
    val context = LocalContext.current
    val favorites by Prefs.favorites.collectAsState()
    var renommer by remember { mutableStateOf(false) }
    var supprimer by remember { mutableStateOf(false) }
    val t = typeOf(f.name)
    val fav = f.absolutePath in favorites

    if (renommer) {
        InputDialog(title = "Renommer", initial = f.nameWithoutExtension, label = "Nouveau nom", confirm = "Renommer", onDismiss = fermer, onConfirm = { n ->
            val r = Files.rename(f, n)
            Files.toast(context, if (r != null) "Renommé : ${r.name}" else "Ce nom existe déjà ou n'est pas accepté.")
            Changements.version.value++; fermer()
        })
        return
    }
    if (supprimer) {
        ConfirmDialog(
            title = "Supprimer ce fichier ?",
            message = "« ${f.name} » sera retiré du téléphone. Une copie reste dans Outils > Copies de secours (les 40 dernières sont gardées).",
            confirm = "Supprimer", onDismiss = fermer
        ) {
            // sans copie de secours réussie, on ne supprime rien
            val ok = Files.backup(context, f, toujours = true) && f.delete()
            if (ok) { Prefs.removeRecent(f.absolutePath); if (fav) Prefs.toggleFavorite(f.absolutePath) }
            Files.toast(context, if (ok) "Fichier supprimé" else "Impossible de supprimer ce fichier.")
            Changements.version.value++; fermer()
        }
        return
    }

    ModalBottomSheet(onDismissRequest = fermer, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Surface1) {
        Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
            Row(Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                TypeBadge(t)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(f.name, color = TextMain, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${Files.sizeLabel(f.length())} · ${f.parentFile?.name ?: ""} · ${Files.dateLabel(f.lastModified())}", color = TextDim, style = MaterialTheme.typography.bodySmall)
                }
            }
            HorizontalDivider(color = Outline.copy(alpha = 0.5f))
            if (f.exists()) {
                if (t in listOf(DocType.WORD, DocType.EXCEL, DocType.POWERPOINT)) Action(Icons.Outlined.Edit, "Modifier") {
                    fermer(); Prefs.addRecent(f.absolutePath); Nav.push(Screen.Viewer(Doc(f, f.name), edit = true))
                }
                if (t == DocType.PDF) Action(Icons.Outlined.Edit, "Annoter, signer, corriger") { fermer(); val d = Doc(f, f.name); Nav.open(d); Nav.push(Screen.Annotate(d, 0)) }
                Action(Icons.Outlined.Share, "Envoyer") { fermer(); Files.share(context, listOf(f)) }
                Action(if (fav) Icons.Outlined.Star else Icons.Outlined.StarBorder, if (fav) "Retirer des favoris" else "Ajouter aux favoris") { Prefs.toggleFavorite(f.absolutePath); fermer() }
                Action(Icons.Outlined.DriveFileRenameOutline, "Renommer") { renommer = true }
                Action(Icons.Outlined.ContentCopy, "Dupliquer") {
                    val r = runCatching { f.copyTo(Files.siblingName(f, "copie")) }.getOrNull()
                    Files.toast(context, if (r != null) "Copie : ${r.name}" else "La copie a échoué.")
                    Changements.version.value++; fermer()
                }
                Action(Icons.Outlined.OpenInNew, "Ouvrir avec une autre appli") { fermer(); Files.openWithOther(context, f) }
            }
            if (retirer != null) Action(Icons.Outlined.PlaylistRemove, "Retirer de la liste") { retirer(); fermer() }
            if (f.exists()) Action(Icons.Outlined.DeleteOutline, "Supprimer", MaterialTheme.colorScheme.error) { supprimer = true }
        }
    }
}

@Composable
private fun Action(icone: ImageVector, texte: String, couleur: Color = TextMain, faire: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = faire).padding(horizontal = 24.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icone, null, tint = couleur, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(18.dp))
        Text(texte, color = couleur)
    }
}

// ---------------------------------------------------------------------------
// Créer un document
// ---------------------------------------------------------------------------

@Composable
fun NouveauDocument(marge: Int = 16) {
    val context = LocalContext.current
    var choix by remember { mutableStateOf<DocType?>(null) }
    Row(Modifier.fillMaxWidth().padding(horizontal = marge.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(DocType.WORD to "Word", DocType.EXCEL to "Excel", DocType.POWERPOINT to "Diapos", DocType.TEXT to "Note").forEach { (t, nom) ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(typeColor(t).copy(alpha = 0.12f)).clickable { choix = t }.padding(vertical = 13.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(if (t == DocType.TEXT) Icons.AutoMirrored.Outlined.Article else typeIcon(t), null, tint = typeColor(t), modifier = Modifier.size(26.dp))
                Spacer(Modifier.height(5.dp))
                Text(nom, color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
    choix?.let { t ->
        val (titre, modele) = when (t) {
            DocType.WORD -> "Nouveau document Word" to "vierge.docx"
            DocType.EXCEL -> "Nouveau classeur Excel" to "vierge.xlsx"
            DocType.POWERPOINT -> "Nouvelle présentation" to "vierge.pptx"
            else -> "Nouvelle note" to ""
        }
        InputDialog(title = titre, message = "Le fichier sera rangé dans Documents/All Blue.", label = "Nom du fichier", confirm = "Créer", onDismiss = { choix = null }) { nom ->
            choix = null
            runCatching {
                if (modele.isEmpty()) Files.freeName(File(Files.outputFolder(), Files.sanitize(nom.trim()) + ".txt"), "txt").apply { writeText("") }
                else Files.createFrom(context, modele, nom)
            }.onSuccess { f ->
                Prefs.addRecent(f.absolutePath)
                Nav.push(Screen.Viewer(Doc(f, f.name), edit = true))
            }.onFailure { Files.toast(context, "Création impossible : autorisez d'abord l'accès aux fichiers.") }
        }
    }
}
