package com.potpals.app

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

// The photo window, in the same 240 x 300 space the plants are drawn in.
private const val LEFT = 18f
private const val TOP = 2f
private const val WIDE = 204f
private const val TALL = WIDE * PhotoStore.TALL / PhotoStore.WIDE
private const val FAR = 0.5f
private val Dome = Path().apply {
    val round = CornerRadius(WIDE * Cartoon.DOME, WIDE * Cartoon.DOME)
    addRoundRect(RoundRect(Rect(LEFT, TOP, LEFT + WIDE, TOP + TALL), round, round, CornerRadius.Zero, CornerRadius.Zero))
}

/** Adds or changes the type and cartoon of a plant that is already in the garden. */
@Composable
fun EditCustomScreen(plant: Plant, onDone: () -> Unit) {
    val context = LocalContext.current
    var kind by rememberSaveable { mutableStateOf(plant.customKind.orEmpty()) }
    var cartoon by rememberSaveable { mutableStateOf(plant.photo) }
    Column(
        Modifier.fillMaxSize().background(Ink.Page).systemBarsPadding().imePadding().padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        TopRow(plant.name, onDone)
        CustomStep(kind, { kind = it }, cartoon, { cartoon = it }, "Save without a photo", "Save") {
            cartoon?.let { PhotoStore.keep(context, it) }
            // A new type may no longer match the family it was in.
            val changed = plant.copy(customKind = kind.trim(), photo = cartoon)
            GardenStore.put(if (changed.sameKind(plant)) changed else changed.copy(family = null))
            if (plant.photo != null && plant.photo != cartoon) PhotoStore.delete(context, plant.photo)
            onDone()
        }
    }
}

/** For plants we have no drawing of: say what it is, and let its photo become the drawing. */
@Composable
fun ColumnScope.CustomStep(kind: String, onKind: (String) -> Unit, cartoon: String?, onCartoon: (String?) -> Unit, skip: String = "Skip the photo", finish: String = "Looks good", onNext: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var source by rememberSaveable { mutableStateOf<String?>(null) }
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var trouble by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var middle by remember { mutableStateOf(Offset(0.5f, 0.4f)) }

    val focus = LocalFocusManager.current
    fun use(uri: Uri?) { if (uri != null) { trouble = null; onCartoon(null); photo = null; source = uri.toString() } }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) use(pending?.let(Uri::parse)) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { use(it) }
    LaunchedEffect(source) {
        val from = source ?: return@LaunchedEffect
        zoom = 1f; middle = Offset(0.5f, 0.4f)
        photo = withContext(Dispatchers.IO) { PhotoStore.read(context, Uri.parse(from)) }
        if (photo == null) { source = null; trouble = "That photo couldn't be opened. Please try another." }
    }
    fun openCamera() {
        focus.clearFocus()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", PhotoStore.cameraFile(context))
        pending = uri.toString()
        try { camera.launch(uri) } catch (e: ActivityNotFoundException) { trouble = "No camera app was found. Choose a photo instead." }
    }
    fun openGallery() {
        focus.clearFocus()
        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    /** Where the photo sits in the window: its left, top and scale. Zoomed out, it may be smaller than the window. */
    fun place(b: Bitmap): Triple<Float, Float, Float> {
        val s = max(WIDE / b.width, TALL / b.height) * zoom
        val x = (WIDE / 2 - middle.x * b.width * s).coerceIn(minOf(0f, WIDE - b.width * s), max(0f, WIDE - b.width * s))
        val y = (TALL / 2 - middle.y * b.height * s).coerceIn(minOf(0f, TALL - b.height * s), max(0f, TALL - b.height * s))
        return Triple(x, y, s)
    }

    val shot = photo
    if (shot == null || cartoon != null) {
        Text("What plant is it?", style = Type.Title)
        NameField(kind, onKind, "Plant type, such as Jade plant", 28)
    }
    if (cartoon != null) {
        Text("Here it is, in a pot of its own!", style = Type.Heading)
        PlantCharacter(Personality.Explorer, Species.Other, Mood.Happy, Modifier.width(230.dp).align(Alignment.CenterHorizontally), photo = cartoon)
        SketchButton(finish, onNext, Modifier.fillMaxWidth(), enabled = kind.isNotBlank(), icon = Doodle.Check)
        if (kind.isBlank()) Text("Fill in the plant type above to carry on.", Modifier.fillMaxWidth(), style = Type.Quiet, textAlign = TextAlign.Center)
        SketchButton(if (shot != null) "Adjust the photo" else "Try another photo", { onCartoon(null) }, Modifier.fillMaxWidth(), Ink.Paper)
    } else if (shot != null) {
        val image = remember(shot) { shot.asImageBitmap() }
        val art = remember { artFor(Species.Other) }
        Text("Fit the leaves above the pot", style = Type.Heading)
        Text("Drag the photo until all the leaves are in the frame and the real pot is below it.", style = Type.Quiet)
        Canvas(Modifier.width(290.dp).align(Alignment.CenterHorizontally).aspectRatio(240f / 300f)
            .semantics { contentDescription = "Your photo, above a cartoon pot. Drag to move it." }
            .pointerInput(shot) {
                val unit = size.width / 240f
                detectTransformGestures { _, pan, pinch, _ ->
                    zoom = (zoom * pinch).coerceIn(FAR, 5f)
                    val (x, y, s) = place(shot)
                    middle = Offset((WIDE / 2 - x - pan.x / unit) / (shot.width * s), (TALL / 2 - y - pan.y / unit) / (shot.height * s))
                }
            }) {
            scale(size.width / 240f, Offset.Zero) {
                val (x, y, s) = place(shot)
                clipPath(Dome) {
                    drawPath(Dome, Ink.Paper)
                    translate(LEFT + x, TOP + y) { scale(s, Offset.Zero) { drawImage(image) } }
                }
                drawPath(Dome, Ink.Line, style = Stroke(2.4f))
                drawPlant(Look(Personality.Explorer, Mood.Happy, art, 1f, Pose(left = -58f, right = -58f), 0f, grown = 0f, awake = false))
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
            SketchButton("Smaller", { zoom = (zoom / 1.25f).coerceAtLeast(FAR) }, Modifier.weight(1f), Ink.Paper)
            SketchButton("Bigger", { zoom = (zoom * 1.25f).coerceAtMost(5f) }, Modifier.weight(1f), Ink.Paper)
        }
        trouble?.let { Text(it, style = Type.Strong) }
        SketchButton(if (busy) "Drawing…" else "Turn it into a cartoon", {
            busy = true; trouble = null
            scope.launch {
                val (x, y, s) = place(shot)
                val k = PhotoStore.WIDE / WIDE
                val made = withContext(Dispatchers.Default) { PhotoStore.cartoon(context, shot, x * k, y * k, s * k) }
                busy = false
                if (made == null) trouble = "We couldn't pick out the leaves. A photo against a plain wall works best." else onCartoon(made)
            }
        }, Modifier.fillMaxWidth(), enabled = !busy)
        SketchButton("Use another photo", { photo = null; source = null }, Modifier.fillMaxWidth(), Ink.Paper)
    } else if (source == null) {
        Text("Now show us your plant", Modifier.padding(top = 10.dp), style = Type.Heading)
        Text("We'll turn its photo into a cartoon. A plain wall behind it works best. The photo never leaves your phone.", style = Type.Quiet)
        trouble?.let { Text(it, style = Type.Strong) }
        SketchButton("Take a photo", ::openCamera, Modifier.fillMaxWidth(), icon = Doodle.Camera)
        SketchButton("Choose a photo", ::openGallery, Modifier.fillMaxWidth(), Ink.Lilac)
        SketchButton(skip, onNext, Modifier.fillMaxWidth(), Ink.Paper, enabled = kind.isNotBlank())
        if (kind.isBlank()) Text("Fill in the plant type above to carry on.", Modifier.fillMaxWidth(), style = Type.Quiet, textAlign = TextAlign.Center)
    } else Text("Opening your photo…", style = Type.Quiet)
}
