package com.thousandlabs.allblue.pdf

import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.mutableIntStateOf
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.HideSource
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thousandlabs.allblue.Nav
import com.thousandlabs.allblue.data.Doc
import com.thousandlabs.allblue.data.Files
import com.thousandlabs.allblue.ui.BarBg
import com.thousandlabs.allblue.ui.ViewerBg
import com.thousandlabs.allblue.ui.Accent
import com.thousandlabs.allblue.ui.ConfirmDialog
import com.thousandlabs.allblue.ui.InputDialog
import com.thousandlabs.allblue.ui.Surface1
import com.thousandlabs.allblue.ui.TextDim
import com.thousandlabs.allblue.ui.TextMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class Tool(val label: String) {
    MOVE("Déplacer"), PEN("Stylo"), HIGHLIGHT("Surligneur"), TEXT("Texte"), FIX("Corriger"), SHAPE("Formes"), IMAGE("Image"), SIGN("Signature"), ERASE("Gomme"), MASK("Masquer")
}

private val inkColors = listOf(
    Color(0xFF111111) to "Noir", Color(0xFF1E5BD8) to "Bleu", Color(0xFFD62828) to "Rouge", Color(0xFF138A4B) to "Vert",
    Color(0xFFE8702A) to "Orange", Color(0xFF7B4FD8) to "Violet", Color(0xFFFFFFFF) to "Blanc"
)
private val highlightColors = listOf(
    Color(0xFFFFE14D) to "Jaune", Color(0xFF7CF29A) to "Vert", Color(0xFF7FD3FF) to "Bleu", Color(0xFFFF9ED2) to "Rose"
)

fun signatureFile(context: android.content.Context) = File(context.filesDir, "signature.png")

@Composable
fun AnnotateScreen(doc: Doc, startPage: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var engine by remember { mutableStateOf<PdfEngine?>(null) }
    LaunchedEffect(Unit) { engine = runCatching { PdfEngine.open(doc.file) }.getOrNull() }
    DisposableEffect(engine) { val e = engine; onDispose { e?.close() } }

    var page by remember { mutableIntStateOf(startPage) }
    val marks = remember { HashMap<Int, SnapshotStateList<Mark>>() }
    fun pageMarks(p: Int) = marks.getOrPut(p) { mutableStateListOf() }
    val total = marks.values.sumOf { it.size }

    var tool by remember { mutableStateOf(Tool.PEN) }
    var inkColor by remember { mutableStateOf(inkColors[1].first) }
    var hlColor by remember { mutableStateOf(highlightColors[0].first) }
    var thickness by remember { mutableFloatStateOf(0.5f) }
    var showColors by remember { mutableStateOf(false) }
    var textAt by remember { mutableStateOf<P?>(null) }
    var shape by remember { mutableStateOf(Shape.RECT) }
    var selection by remember { mutableIntStateOf(-1) }
    LaunchedEffect(page, tool) { selection = -1 }
    // correction d'un texte existant : lignes de la page, ligne touchée
    var lines by remember { mutableStateOf<List<TextLine>?>(null) }
    var fixing by remember { mutableStateOf<TextLine?>(null) }
    LaunchedEffect(page, tool) {
        if (tool == Tool.FIX) {
            lines = null
            lines = withContext(Dispatchers.IO) { PdfTools.lines(doc.file, page) }
            if (lines!!.isEmpty()) Files.toast(context, "Cette page n'a pas de texte modifiable (page scannée).")
        }
    }
    var pageBmp by remember { mutableStateOf<Bitmap?>(null) }
    // zoom à deux doigts pendant l'annotation
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(page) { zoom = 1f; pan = Offset.Zero }
    val pickImage = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val b = withContext(Dispatchers.IO) { runCatching { PdfTools.loadImage(Files.docFromUri(context, uri, "image/jpeg").file, 1600) }.getOrNull() }
            if (b == null) Files.toast(context, "Cette image n'a pas pu être lue.")
            else { pageMarks(page).add(ImageMark(P(0.3f, 0.3f), 0.4f, b.height.toFloat() / b.width, b)); tool = Tool.MOVE; }
        }
    }
    var showSignPad by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var saveMenu by remember { mutableStateOf(false) }

    var signature by remember { mutableStateOf(signatureFile(context).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }) }

    androidx.activity.compose.BackHandler { if (total > 0) confirmLeave = true else Nav.pop() }

    fun save(asCopy: Boolean) {
        scope.launch {
            Nav.busy.value = "Enregistrement…"
            val tmp = File(File(context.cacheDir, "travail").apply { mkdirs() }, "annot_${System.currentTimeMillis()}.pdf")
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    PdfTools.applyMarks(doc.file, marks.mapValues { it.value.toList() }, tmp)
                    if (asCopy) {
                        val out = Files.siblingName(doc.file, "annoté")
                        tmp.copyTo(out, overwrite = true); tmp.delete()
                        Doc(out, out.name)
                    } else Files.replaceDocument(context, doc, tmp)
                }
            }
            Nav.busy.value = null
            result.onSuccess { d ->
                engine?.close(); engine = null
                Files.toast(context, if (asCopy) "Enregistré : ${d.name}" else "Annotations enregistrées")
                com.thousandlabs.allblue.data.Prefs.addRecent(d.file.absolutePath)
                Nav.reopen(d)
            }.onFailure { Files.toast(context, "L'enregistrement a échoué.") }
        }
    }

    Column(Modifier.fillMaxSize().background(ViewerBg)) {
        // ---------- Barre du haut ----------
        Row(
            Modifier.fillMaxWidth().background(BarBg).statusBarsPadding().height(56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { if (total > 0) confirmLeave = true else Nav.pop() }) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Retour", tint = TextMain)
            }
            Text("Modifier le PDF", color = TextMain, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            IconButton(onClick = { pageMarks(page).removeLastOrNull() }, enabled = pageMarks(page).isNotEmpty()) {
                Icon(Icons.AutoMirrored.Outlined.Undo, "Annuler", tint = if (pageMarks(page).isNotEmpty()) TextMain else TextDim)
            }
            Box {
                Button(onClick = { saveMenu = true }, enabled = total > 0) { Text("Enregistrer") }
                DropdownMenu(expanded = saveMenu, onDismissRequest = { saveMenu = false }) {
                    DropdownMenuItem(text = { Text("Enregistrer dans ce fichier") }, onClick = { saveMenu = false; save(false) })
                    DropdownMenuItem(text = { Text("Enregistrer une copie") }, onClick = { saveMenu = false; save(true) })
                }
            }
        }

        // ---------- Page ----------
        val eng = engine
        Box(
            Modifier.weight(1f).fillMaxWidth().clipToBounds().pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        if (e.changes.count { it.pressed } >= 2) {
                            zoom = (zoom * e.calculateZoom()).coerceIn(1f, 5f)
                            val m = Offset(size.width * (zoom - 1f) / 2f, size.height * (zoom - 1f) / 2f)
                            val p = pan + e.calculatePan()
                            pan = Offset(p.x.coerceIn(-m.x, m.x), p.y.coerceIn(-m.y, m.y))
                            e.changes.forEach { it.consume() }
                        }
                    } while (e.changes.any { it.pressed })
                }
            }.padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            if (eng != null) {
                val (pw, ph) = eng.pageSizes[page]
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val ratio = pw.toFloat() / ph
                    val fitW = minOf(maxWidth.value, maxHeight.value * ratio)
                    var bmp by remember(page) { mutableStateOf<Bitmap?>(null) }
                    val nettete = if (zoom > 1.4f) 2.6f else 1.6f
                    LaunchedEffect(page, nettete) { eng.render(page, (constraints.maxWidth * nettete).toInt().coerceAtMost(2800))?.let { bmp = it; pageBmp = it } }
                    Box(Modifier.width(fitW.dp).aspectRatio(ratio).graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y }.background(Color.White)) {
                        bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
                        DrawingLayer(
                            marks = pageMarks(page),
                            tool = tool,
                            color = if (tool == Tool.HIGHLIGHT) hlColor else if (tool == Tool.MASK) Color.Black else inkColor,
                            width = if (tool == Tool.HIGHLIGHT) 0.012f + thickness * 0.03f else 0.0015f + thickness * 0.006f,
                            signature = signature,
                            shape = shape,
                            ratio = ratio,
                            lines = if (tool == Tool.FIX) lines.orEmpty() else emptyList(),
                            selection = selection,
                            onSelect = { selection = it },
                            onFix = { fixing = it },
                            onTextAt = { textAt = it },
                            onNeedSignature = { showSignPad = true }
                        )
                    }
                }
            }
        }

        // ---------- Outils ----------
        Column(Modifier.fillMaxWidth().background(BarBg).navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp)) {
            if (eng != null && eng.pageCount > 1) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = { if (page > 0) page-- }, enabled = page > 0) { Icon(Icons.Outlined.ChevronLeft, "Page précédente", tint = TextMain) }
                    Text("Page ${page + 1} sur ${eng.pageCount}", color = TextDim, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    IconButton(onClick = { if (page < eng.pageCount - 1) page++ }, enabled = page < eng.pageCount - 1) { Icon(Icons.Outlined.ChevronRight, "Page suivante", tint = TextMain) }
                }
            }
            if (tool == Tool.PEN || tool == Tool.HIGHLIGHT || tool == Tool.SHAPE || tool == Tool.TEXT) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(if (tool == Tool.TEXT) "Taille" else "Épaisseur", color = TextDim, fontSize = 12.sp)
                    Slider(value = thickness, onValueChange = { thickness = it }, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
                    val c = if (tool == Tool.HIGHLIGHT) hlColor else inkColor
                    Box {
                        Box(Modifier.size(30.dp).background(c, CircleShape).border(2.dp, Color.White, CircleShape).clickable { showColors = true })
                        DropdownMenu(expanded = showColors, onDismissRequest = { showColors = false }) {
                            (if (tool == Tool.HIGHLIGHT) highlightColors else inkColors).forEach { (col, name) ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    leadingIcon = { Box(Modifier.size(20.dp).background(col, CircleShape)) },
                                    onClick = { if (tool == Tool.HIGHLIGHT) hlColor = col else inkColor = col; showColors = false }
                                )
                            }
                        }
                    }
                }
            }
            if (tool == Tool.SHAPE) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Shape.entries.forEach { f -> androidx.compose.material3.FilterChip(selected = shape == f, onClick = { shape = f }, label = { Text(f.label) }) }
            }
            if (tool == Tool.MOVE) Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                val liste = pageMarks(page)
                val m = liste.getOrNull(selection)
                Text(if (m == null) "Touchez une annotation pour la déplacer." else "Faites glisser pour déplacer.", color = TextDim, fontSize = 12.sp, modifier = Modifier.weight(1f))
                if (m != null) {
                    if (m !is StrokeMark && m !is FixMark) {
                        IconButton(onClick = { liste[selection] = m.scaled(0.87f) }) { Icon(Icons.Outlined.ZoomOut, "Réduire", tint = TextMain) }
                        IconButton(onClick = { liste[selection] = m.scaled(1.15f) }) { Icon(Icons.Outlined.ZoomIn, "Agrandir", tint = TextMain) }
                    }
                    IconButton(onClick = { liste.removeAt(selection); selection = -1 }) { Icon(Icons.Outlined.DeleteOutline, "Supprimer", tint = TextMain) }
                }
            }
            val aide = when (tool) {
                Tool.FIX -> "Touchez une ligne de texte pour la corriger."
                Tool.ERASE -> "Touchez une annotation ajoutée pour l'effacer."
                Tool.MASK -> "Tracez un rectangle : l'information sera supprimée du fichier. La page devient une image."
                else -> null
            }
            if (aide != null) Text(aide, color = TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            if (tool == Tool.SIGN && signature != null) {
                TextButton(onClick = { showSignPad = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Refaire ma signature") }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.SpaceEvenly) {
                Tool.entries.forEach { t ->
                    val icon = when (t) {
                        Tool.MOVE -> Icons.Outlined.OpenWith
                        Tool.FIX -> Icons.Outlined.Spellcheck
                        Tool.SHAPE -> Icons.Outlined.Category
                        Tool.IMAGE -> Icons.Outlined.Image
                        Tool.ERASE -> Icons.Outlined.CleaningServices
                        Tool.PEN -> Icons.Outlined.Edit
                        Tool.HIGHLIGHT -> Icons.Outlined.BorderColor
                        Tool.TEXT -> Icons.Outlined.TextFields
                        Tool.SIGN -> Icons.Outlined.Gesture
                        Tool.MASK -> Icons.Outlined.HideSource
                    }
                    val sel = t == tool
                    Column(
                        Modifier.background(if (sel) Accent.copy(alpha = 0.2f) else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable {
                                tool = t
                                if (t == Tool.SIGN && signature == null) showSignPad = true
                                if (t == Tool.IMAGE) pickImage.launch("image/*")
                            }.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(icon, t.label, tint = if (sel) Accent else TextMain)
                        Text(t.label, color = if (sel) Accent else TextDim, fontSize = 11.sp)
                    }
                }
            }
        }
    }

    textAt?.let { pos ->
        InputDialog(
            title = "Ajouter du texte",
            label = "Texte",
            singleLine = false,
            confirm = "Ajouter",
            onDismiss = { textAt = null },
            onConfirm = { t ->
                pageMarks(page).add(TextMark(pos, t, 0.012f + thickness * 0.03f, inkColor.toArgb()))
                textAt = null
            }
        )
    }

    fixing?.let { l ->
        InputDialog(title = "Corriger le texte", initial = l.text.trim(), label = "Texte de la ligne", singleLine = false, confirm = "Corriger",
            onDismiss = { fixing = null }, onConfirm = { t ->
                val (encre, fond) = couleurs(pageBmp, l)
                val liste = pageMarks(page)
                liste.removeAll { it is FixMark && it.line === l }
                if (t.trim() != l.text.trim()) liste.add(FixMark(l, t.replace('\n', ' ').trim(), encre, fond))
                fixing = null
            })
    }

    if (showSignPad) {
        SignaturePad(onDismiss = { showSignPad = false }, onSaved = { b ->
            signature = b
            showSignPad = false
            runCatching { signatureFile(context).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            Files.toast(context, "Signature enregistrée. Touchez la page pour la placer.")
        })
    }

    if (confirmLeave) {
        ConfirmDialog(
            title = "Quitter sans enregistrer ?",
            message = "Vos annotations seront perdues.",
            confirm = "Quitter",
            onDismiss = { confirmLeave = false },
            onConfirm = { confirmLeave = false; Nav.pop() }
        )
    }
}

/** Couleurs de l'encre et du fond autour d'une ligne, relevées sur l'image de la page. */
private fun couleurs(b: Bitmap?, l: TextLine): Pair<Int, Int> {
    val noir = 0xFF111111.toInt(); val blanc = 0xFFFFFFFF.toInt()
    if (b == null || b.isRecycled) return noir to blanc
    val x0 = (l.l * b.width).toInt().coerceIn(0, b.width - 1); val x1 = (l.r * b.width).toInt().coerceIn(x0, b.width - 1)
    val y0 = (l.t * b.height).toInt().coerceIn(0, b.height - 1); val y1 = (l.b * b.height).toInt().coerceIn(y0, b.height - 1)
    val compte = HashMap<Int, Int>()
    val pasX = ((x1 - x0) / 160).coerceAtLeast(1)
    for (y in y0..y1) for (x in x0..x1 step pasX) { val c = b.getPixel(x, y); compte[c] = (compte[c] ?: 0) + 1 }
    // le fond est la couleur la plus fréquente ; l'encre, la plus éloignée du fond parmi les couleurs courantes
    val fond = compte.maxByOrNull { it.value }?.key ?: blanc
    fun ecart(c: Int) = kotlin.math.abs(android.graphics.Color.red(c) - android.graphics.Color.red(fond)) +
        kotlin.math.abs(android.graphics.Color.green(c) - android.graphics.Color.green(fond)) + kotlin.math.abs(android.graphics.Color.blue(c) - android.graphics.Color.blue(fond))
    val encre = compte.keys.maxByOrNull { ecart(it) }?.takeIf { ecart(it) > 60 } ?: noir
    return encre to fond
}

@Composable
private fun DrawingLayer(
    marks: SnapshotStateList<Mark>,
    tool: Tool,
    color: Color,
    width: Float,
    signature: Bitmap?,
    shape: Shape,
    ratio: Float,
    lines: List<TextLine>,
    selection: Int,
    onSelect: (Int) -> Unit,
    onFix: (TextLine) -> Unit,
    onTextAt: (P) -> Unit,
    onNeedSignature: () -> Unit
) {
    var size by remember { mutableStateOf(IntSize(1, 1)) }
    val current = remember { mutableStateListOf<P>() }
    var boxStart by remember { mutableStateOf<P?>(null) }
    var boxEnd by remember { mutableStateOf<P?>(null) }
    fun norm(o: Offset) = P((o.x / size.width).coerceIn(0f, 1f), (o.y / size.height).coerceIn(0f, 1f))

    fun touchee(p: P): Int = marks.indexOfLast { m ->
        val c = m.bounds(ratio)
        p.x in c[0] - 0.025f..c[2] + 0.025f && p.y in c[1] - 0.025f * ratio..c[3] + 0.025f * ratio
    }
    val choisie by androidx.compose.runtime.rememberUpdatedState(selection)

    val gestures = when (tool) {
        Tool.IMAGE -> Modifier
        Tool.MOVE -> Modifier.pointerInput(tool) {
            detectTapGestures { onSelect(touchee(norm(it))) }
        }.pointerInput("glisser") {
            var i = -1
            detectDragGestures(
                onDragStart = { o ->
                    val p = norm(o); val t = touchee(p)
                    val c = marks.getOrNull(choisie)?.bounds(ratio)
                    i = if (c != null && p.x in c[0]..c[2] && p.y in c[1]..c[3]) choisie else t
                    onSelect(i)
                },
                onDrag = { ch, d -> ch.consume(); marks.getOrNull(i)?.let { marks[i] = it.moved(d.x / size.width, d.y / size.height) } }
            )
        }
        Tool.ERASE -> Modifier.pointerInput(tool) { detectTapGestures { val i = touchee(norm(it)); if (i >= 0) marks.removeAt(i) } }
        Tool.FIX -> Modifier.pointerInput(tool, lines) {
            detectTapGestures { o ->
                val p = norm(o)
                lines.filter { p.x in it.l - 0.02f..it.r + 0.02f && p.y in it.t - 0.008f..it.b + 0.008f }
                    .minByOrNull { kotlin.math.abs((it.t + it.b) / 2 - p.y) }?.let(onFix)
            }
        }
        Tool.SHAPE -> Modifier.pointerInput(tool, shape, color, width) {
            detectDragGestures(
                onDragStart = { boxStart = norm(it); boxEnd = norm(it) },
                onDrag = { change, _ -> change.consume(); boxEnd = norm(change.position) },
                onDragEnd = {
                    val a = boxStart; val b = boxEnd
                    if (a != null && b != null && kotlin.math.hypot(a.x - b.x, a.y - b.y) > 0.012f) marks.add(ShapeMark(shape, a, b, color.toArgb(), width))
                    boxStart = null; boxEnd = null
                },
                onDragCancel = { boxStart = null; boxEnd = null }
            )
        }
        Tool.PEN, Tool.HIGHLIGHT -> Modifier.pointerInput(tool, color, width) {
            detectDragGestures(
                onDragStart = { current.clear(); current.add(norm(it)) },
                onDrag = { change, _ -> change.consume(); current.add(norm(change.position)) },
                onDragEnd = {
                    if (current.size > 1) {
                        // Surligneur : trait horizontal bien droit, comme un vrai surligneur
                        val pts = if (tool == Tool.HIGHLIGHT && kotlin.math.abs(current.last().y - current.first().y) < 0.03f) {
                            val y = current.map { it.y }.average().toFloat()
                            listOf(P(current.first().x, y), P(current.last().x, y))
                        } else current.toList()
                        marks.add(StrokeMark(pts, color.toArgb(), width, tool == Tool.HIGHLIGHT))
                    }
                    current.clear()
                },
                onDragCancel = { current.clear() }
            )
        }
        Tool.MASK -> Modifier.pointerInput(tool) {
            detectDragGestures(
                onDragStart = { boxStart = norm(it); boxEnd = norm(it) },
                onDrag = { change, _ -> change.consume(); boxEnd = norm(change.position) },
                onDragEnd = {
                    val a = boxStart; val b = boxEnd
                    if (a != null && b != null && kotlin.math.abs(a.x - b.x) > 0.01f && kotlin.math.abs(a.y - b.y) > 0.005f) {
                        marks.add(BoxMark(a, b, android.graphics.Color.BLACK))
                    }
                    boxStart = null; boxEnd = null
                },
                onDragCancel = { boxStart = null; boxEnd = null }
            )
        }
        Tool.TEXT -> Modifier.pointerInput(tool) { detectTapGestures { onTextAt(norm(it)) } }
        Tool.SIGN -> Modifier.pointerInput(tool, signature) {
            detectTapGestures { o ->
                val s = signature
                if (s == null) onNeedSignature()
                else {
                    val w = 0.32f
                    val ratio = s.height.toFloat() / s.width
                    val p = norm(o)
                    // la signature est centrée sur le doigt
                    val hNorm = w * ratio * size.width / size.height
                    marks.add(ImageMark(P((p.x - w / 2).coerceIn(0f, 1f - w), (p.y - hNorm / 2).coerceAtLeast(0f)), w, ratio, s))
                }
            }
        }
    }

    Canvas(
        Modifier.fillMaxSize()
            .onSizeChanged { size = IntSize(it.width.coerceAtLeast(1), it.height.coerceAtLeast(1)) }
            .then(gestures)
    ) {
        marks.forEach { drawMark(it) }
        if (current.size > 1) drawPoints(current, color, width, tool == Tool.HIGHLIGHT)
        val a = boxStart; val b = boxEnd
        lines.forEach { l ->
            drawRect(Color(0x222F6FE0), Offset(l.l * this.size.width, l.t * this.size.height), Size((l.r - l.l) * this.size.width, (l.b - l.t) * this.size.height))
        }
        marks.getOrNull(selection)?.let { m ->
            val c = m.bounds(ratio); val j = 6.dp.toPx()
            drawRect(Color(0xFF2F6FE0), Offset(c[0] * this.size.width - j, c[1] * this.size.height - j),
                Size((c[2] - c[0]) * this.size.width + 2 * j, (c[3] - c[1]) * this.size.height + 2 * j),
                style = Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 9f))))
        }
        if (a != null && b != null && tool == Tool.SHAPE) drawMark(ShapeMark(shape, a, b, color.toArgb(), width))
        else if (a != null && b != null) {
            drawRect(Color.Black.copy(alpha = 0.6f), Offset(minOf(a.x, b.x) * this.size.width, minOf(a.y, b.y) * this.size.height),
                Size(kotlin.math.abs(a.x - b.x) * this.size.width, kotlin.math.abs(a.y - b.y) * this.size.height))
        }
    }
}

private fun DrawScope.drawPoints(points: List<P>, color: Color, width: Float, highlighter: Boolean) {
    val path = Path()
    points.forEachIndexed { i, p ->
        val x = p.x * size.width; val y = p.y * size.height
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(
        path, if (highlighter) color.copy(alpha = 0.4f) else color,
        style = Stroke(width = width * size.width, cap = if (highlighter) StrokeCap.Square else StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawMark(m: Mark) {
    when (m) {
        is StrokeMark -> drawPoints(m.points, Color(m.color), m.width, m.highlighter)
        is TextMark -> {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = m.color
                textSize = m.size * size.width
            }
            m.text.split('\n').forEachIndexed { i, line ->
                drawContext.canvas.nativeCanvas.drawText(
                    line, m.pos.x * size.width, m.pos.y * size.height + (i + 0.8f) * paint.textSize * 1.25f, paint
                )
            }
        }
        is ImageMark -> {
            val w = m.w * size.width
            val h = w * m.ratio
            drawImage(
                m.bitmap.asImageBitmap(),
                dstOffset = androidx.compose.ui.unit.IntOffset((m.pos.x * size.width).toInt(), (m.pos.y * size.height).toInt()),
                dstSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1))
            )
        }
        is ShapeMark -> PdfTools.shapePoints(m, size.width / size.height).forEach { drawPoints(it, Color(m.color), m.width, false) }
        is FixMark -> {
            val l = m.line
            drawRect(Color(m.background), Offset((l.l - 0.002f) * size.width, l.t * size.height), Size((l.r - l.l + 0.004f) * size.width, (l.b - l.t) * size.height))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = m.color; textSize = l.size * size.width
                typeface = android.graphics.Typeface.create(if (l.serif) android.graphics.Typeface.SERIF else android.graphics.Typeface.SANS_SERIF, if (l.bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            }
            val place = (0.985f - l.l) * size.width; val large = paint.measureText(m.text)
            if (large > place && place > 0) paint.textSize *= place / large
            drawContext.canvas.nativeCanvas.drawText(m.text, l.l * size.width, (l.b - (l.b - l.t) * 0.22f) * size.height, paint)
        }
        is BoxMark -> drawRect(
            Color(m.color),
            Offset(minOf(m.a.x, m.b.x) * size.width, minOf(m.a.y, m.b.y) * size.height),
            Size(kotlin.math.abs(m.a.x - m.b.x) * size.width, kotlin.math.abs(m.a.y - m.b.y) * size.height)
        )
    }
}

/** Zone pour dessiner sa signature une fois ; elle est ensuite réutilisable sur tous les documents. */
@Composable
private fun SignaturePad(onDismiss: () -> Unit, onSaved: (Bitmap) -> Unit) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    val current = remember { mutableStateListOf<Offset>() }
    var padSize by remember { mutableStateOf(IntSize(1, 1)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ma signature") },
        text = {
            Column {
                Text("Signez avec le doigt dans le cadre.", color = TextDim, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Canvas(
                    Modifier.fillMaxWidth().height(180.dp).background(Color.White, RoundedCornerShape(10.dp))
                        .onSizeChanged { padSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { current.clear(); current.add(it) },
                                onDrag = { c, _ -> c.consume(); current.add(c.position) },
                                onDragEnd = { if (current.size > 1) strokes.add(current.toList()); current.clear() }
                            )
                        }
                ) {
                    (strokes + listOf(current.toList())).forEach { s ->
                        if (s.size < 2) return@forEach
                        val path = Path().apply { moveTo(s[0].x, s[0].y); s.drop(1).forEach { lineTo(it.x, it.y) } }
                        drawPath(path, Color(0xFF0B1D51), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = strokes.isNotEmpty(), onClick = {
                val all = strokes.flatten()
                val pad = 12f
                val minX = (all.minOf { it.x } - pad).coerceAtLeast(0f)
                val minY = (all.minOf { it.y } - pad).coerceAtLeast(0f)
                val maxX = (all.maxOf { it.x } + pad).coerceAtMost(padSize.width.toFloat())
                val maxY = (all.maxOf { it.y } + pad).coerceAtMost(padSize.height.toFloat())
                val w = (maxX - minX).toInt().coerceAtLeast(10)
                val h = (maxY - minY).toInt().coerceAtLeast(10)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val c = android.graphics.Canvas(bmp)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF0B1D51.toInt(); style = Paint.Style.STROKE; strokeWidth = 7f
                    strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
                }
                strokes.forEach { s ->
                    val p = android.graphics.Path()
                    p.moveTo(s[0].x - minX, s[0].y - minY)
                    s.drop(1).forEach { p.lineTo(it.x - minX, it.y - minY) }
                    c.drawPath(p, paint)
                }
                onSaved(bmp)
            }) { Text("Enregistrer") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { strokes.clear() }) { Text("Effacer") }
                TextButton(onClick = onDismiss) { Text("Annuler") }
            }
        }
    )
}
