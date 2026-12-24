package com.pickledgames.stardewvalleyguide.ui.map

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.map.MapFocus
import com.pickledgames.stardewvalleyguide.map.MapGeometry
import com.pickledgames.stardewvalleyguide.map.MapInputs
import com.pickledgames.stardewvalleyguide.map.MapLayer
import com.pickledgames.stardewvalleyguide.map.MapPin
import com.pickledgames.stardewvalleyguide.map.MapPinModel
import com.pickledgames.stardewvalleyguide.map.MapPins
import com.pickledgames.stardewvalleyguide.map.MapState
import com.pickledgames.stardewvalleyguide.map.MapTime
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtScaler
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuOption
import com.pickledgames.stardewvalleyguide.ui.design.StardewPill
import com.pickledgames.stardewvalleyguide.ui.design.StardewPillChoice
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.prescaledDrawFilter
import com.pickledgames.stardewvalleyguide.ui.design.rememberStardewBitmap
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.IntBuffer
import kotlin.math.roundToInt

/*
 * ASV-523: the Map screen. iOS `MapFeatureViewController` (`Packages/MapFeature/Sources/MapFeature/
 * MapFeatureViewController.swift` at `034ccf35`), titled "Map" by `AppShellCoordinator.makeMapScreen(focus:)`
 * (`AppShellCoordinator.swift:459-466`), with the Layers and Time rows of iOS `StardewFilterBar`
 * (`StardewFilterBar.swift:3-12`). The model is ASV-521's [MapState]; this file draws it.
 *
 * - The map is a viewport onto content as large as the viewport times the zoom (iOS: the image view fills the scroll
 *   view's frame and zooms; 1…8). The image is aspect-fit in the unzoomed viewport, sized by the table's `MapImage`,
 *   else the bitmap's own size (iOS `imageRect`), the rect rounded to whole pixels.
 * - The pins are not part of the zoomed content: each zoom or pan moves them to [MapGeometry.pinPoint] in the zoomed
 *   image rect, minus the pan, and their text keeps its size (iOS: scroll-view subviews re-placed on every layout).
 * - Exact goldens (sprint-7a LANES rule 4): at rest the visible part of the image is pre-scaled nearest-neighbour by
 *   [StardewArtScaler.sourceIndices] (ASV-452's integer indices), only the pixels on screen, and drawn 1:1 at whole
 *   pixels; while a finger is down the bitmap is drawn by Skia with `FilterQuality.None` instead, and the pre-scale is
 *   redone when the gesture ends. Zoom is by pinch only: iOS's scroll view has no double tap.
 */

/** The screen's words (iOS `makeMapScreen`'s title and the filter bar's menu title). */
object MapScreenStrings {
    val TITLE: String get() = tr("Map")

    /** A menu row's words (iOS `StardewFilterBar`: `"\(section.title): \(chosen)"`), or the section's title alone. */
    fun menuTitle(section: String, chosen: String?): String = if (chosen == null) section else "$section: $chosen"
}

/** The map's measures and tags (iOS `MapFeatureViewController`'s statics). */
object MapScreenMetric {
    /** The map's viewport (iOS `scrollIdentifier`). */
    const val SCROLL_TAG: String = "map_scroll"

    /** A pin's tag: `map_pin_<MapPinModel.id>` (iOS `accessibilityIdentifier`). */
    fun pinTag(id: String): String = "map_pin_$id"

    const val MINIMUM_ZOOM: Float = 1f
    const val MAXIMUM_ZOOM: Float = 8f

    /** The zoom a focus opens at (iOS `focusZoomScale`). */
    const val FOCUS_ZOOM: Float = 3f

    /** A pin's text stops growing here (iOS `maximumPinTextSize`, a drawn size). */
    const val MAXIMUM_PIN_TEXT_SIZE: Float = 28f

    /** The map's iOS imageset name (`Assets.xcassets/Rotated Map.imageset`, sprint 1's `sv_rotated_map.png`). */
    const val IMAGE_NAME: String = "Rotated Map"
}

/**
 * What the map shows now, for tests (the screen's test hook on [MapScreenMetric.SCROLL_TAG]): the zoom, the content
 * offset ([pan]), the viewport's size, the image's rounded aspect-fit rect in the unzoomed viewport ([imageRect]), and
 * whether the image drawn is the exact pre-scaled one ([atRest]).
 */
data class MapViewportInfo(
    val zoom: Float,
    val pan: Offset,
    val size: IntSize,
    val imageRect: Rect,
    val atRest: Boolean,
) {
    /** The part of the unzoomed viewport shown now (iOS `visibleImageRect`: the scroll view's bounds in the image view). */
    val visibleImageRect: Rect
        get() = Rect(offset = pan / zoom, size = Size(size.width / zoom, size.height / zoom))

    /** Normalized image point ([x], [y]) in the unzoomed viewport. */
    fun imagePoint(x: Double, y: Double): Offset = MapGeometry.pinPoint(Offset(x.toFloat(), y.toFloat()), imageRect)

    /** Normalized image point ([x], [y]) on screen, in the viewport's own pixels. */
    fun screenPoint(x: Double, y: Double): Offset =
        MapGeometry.pinPoint(Offset(x.toFloat(), y.toFloat()), MapGeometry.zoomed(imageRect, zoom)) - pan

    companion object {
        /**
         * The hook's key: a function read when a test asks, so the map never recomposes for its semantics on a zoom or
         * pan.
         */
        val Key = SemanticsPropertyKey<() -> MapViewportInfo>("MapViewportInfo")
    }
}

private var SemanticsPropertyReceiver.mapViewport by MapViewportInfo.Key

/**
 * The map's zoom and pan (iOS the scroll view's `zoomScale` and `contentOffset`), and whether the focus was applied.
 * Screen state: kept across a tab switch and a rotation ([Saver]), never in a store (gate G4). Zoom is
 * [MapScreenMetric.MINIMUM_ZOOM]…[MapScreenMetric.MAXIMUM_ZOOM]; the pan is clamped to the content.
 */
@Stable
class MapViewport internal constructor(zoom: Float, pan: Offset, focusApplied: Boolean) {
    var zoom: Float by mutableFloatStateOf(zoom)
        private set

    /** The content offset: the content point at the viewport's top left. */
    var pan: Offset by mutableStateOf(pan)
        private set

    var focusApplied: Boolean by mutableStateOf(focusApplied)
        private set

    /** The viewport's size in pixels; zero until laid out. */
    var size: IntSize by mutableStateOf(IntSize.Zero)
        private set

    /** Whether a finger is down: the image is drawn scaled by Skia until it lifts. */
    var gesturing: Boolean by mutableStateOf(false)
        internal set

    internal fun resize(size: IntSize) {
        this.size = size
        pan = clamp(pan, zoom)
    }

    /** Zooms to [zoom] (clamped) keeping the viewport point [anchor] on the same content point (the centre by default). */
    fun zoomTo(zoom: Float, anchor: Offset = Offset(size.width / 2f, size.height / 2f)) {
        transform(anchor, Offset.Zero, zoom / this.zoom)
    }

    /** One step of a pinch or drag: zoom by [zoomChange] about [centroid], then move the content with the finger by [panChange]. */
    internal fun transform(centroid: Offset, panChange: Offset, zoomChange: Float) {
        val newZoom = (zoom * zoomChange).coerceIn(MapScreenMetric.MINIMUM_ZOOM, MapScreenMetric.MAXIMUM_ZOOM)
        val factor = newZoom / zoom
        val moved = (pan + centroid) * factor - centroid - panChange
        zoom = newZoom
        pan = clamp(moved, newZoom)
    }

    /**
     * iOS `applyFocusOnce`: on the first layout with a size, zoom to [MapScreenMetric.FOCUS_ZOOM] and centre [pin]
     * ([MapGeometry.offset], rounded to whole pixels). Once: a later layout or a rotation does not re-centre.
     */
    internal fun applyFocusOnce(pin: MapPin?, imageRect: Rect) {
        if (focusApplied || pin == null || size.width <= 0 || size.height <= 0 || imageRect.isEmpty) return
        focusApplied = true
        val newZoom = MapScreenMetric.FOCUS_ZOOM
        val point = MapGeometry.pinPoint(Offset(pin.x.toFloat(), pin.y.toFloat()), MapGeometry.zoomed(imageRect, newZoom))
        val viewport = Size(size.width.toFloat(), size.height.toFloat())
        val offset = MapGeometry.offset(point, viewport, viewport * newZoom)
        zoom = newZoom
        pan = Offset(offset.x.roundToInt().toFloat(), offset.y.roundToInt().toFloat())
    }

    private fun clamp(pan: Offset, zoom: Float): Offset {
        val maxX = maxOf(0f, size.width * zoom - size.width)
        val maxY = maxOf(0f, size.height * zoom - size.height)
        return Offset(pan.x.coerceIn(0f, maxX), pan.y.coerceIn(0f, maxY))
    }

    companion object {
        val Saver = listSaver<MapViewport, Any>(
            save = { listOf(it.zoom, it.pan.x, it.pan.y, it.focusApplied) },
            restore = { MapViewport(it[0] as Float, Offset(it[1] as Float, it[2] as Float), it[3] as Boolean) },
        )
    }
}

/** A viewport at zoom 1, unfocused, saved with the screen. */
@Composable
fun rememberMapViewport(): MapViewport =
    rememberSaveable(saver = MapViewport.Saver) { MapViewport(MapScreenMetric.MINIMUM_ZOOM, Offset.Zero, false) }

/**
 * The [MapState] for [inputs] and [focus]. Its layers and time are screen state (DECISIONS A13): kept in
 * `rememberSaveable`, so a tab switch, a rotation or new [inputs] (a farm or viewed-player switch) keep them; a new
 * visit is a new back-stack entry and opens on the focus's layer (else None) at 9:00 AM. Nothing goes to a store
 * (iOS gate G4: no `ListDisplayOptions` key).
 */
@Composable
fun rememberMapState(inputs: MapInputs, focus: MapFocus?): MapState {
    var savedLayers: List<String>? by rememberSaveable { mutableStateOf(null) }
    var savedTime by rememberSaveable { mutableIntStateOf(MapTime.DEFAULT) }
    val state = remember(inputs, focus) {
        MapState(inputs, focus).apply {
            savedLayers?.let { raw -> setLayers(raw.mapNotNull(MapLayer::fromRaw).toSet()) }
            setTime(savedTime)
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.layers to state.time }.collect { (layers, time) ->
            savedLayers = layers.map { it.raw }.sorted()
            savedTime = time
        }
    }
    return state
}

/**
 * The screen: the bar ("Map": no farm line, no Report, no co-op chrome: iOS's map is not a `ReportableScreen` and not
 * co-op scoped), the Layers pills and the Time menu, then the map filling the rest.
 */
@Composable
fun MapScreen(
    state: MapState,
    pins: MapPins,
    imageName: String,
    modifier: Modifier = Modifier,
    viewport: MapViewport = rememberMapViewport(),
) {
    MapScaffold(modifier) {
        MapFilterBar(state)
        MapView(state, pins, imageName, viewport, Modifier.weight(1f).fillMaxWidth().padding(top = StardewSpace.s))
    }
}

/** The bar alone: the screen while its inputs load (the header-only loading rule). */
@Composable
internal fun MapLoading(modifier: Modifier = Modifier) = MapScaffold(modifier) {}

@Composable
private fun MapScaffold(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(MapScreenStrings.TITLE, Modifier.padding(vertical = StardewSpace.s))
            content()
        }
    }
}

/**
 * iOS `StardewFilterBar` over [MapState.sections]: Layers as one row of pills (its four words fit across), Time as one
 * menu button (21 hours never fit across, so iOS's fit rule makes it a menu titled "Time: 9:00 AM").
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MapFilterBar(state: MapState) {
    val sections = state.sections()
    Column(
        verticalArrangement = Arrangement.spacedBy(MapFilterBarMetric.rowSpacing),
        modifier = Modifier.fillMaxWidth().padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.s),
    ) {
        sections.forEach { section ->
            if (section.key == MapState.TIME_SECTION_KEY) {
                MenuRow(section)
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = section.title },
                ) {
                    section.choices.forEach { choice ->
                        StardewPill(StardewPillChoice(choice.shortTitle, choice.isOn), onSelect = choice.select)
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuRow(section: ListDisplayOptionsMenu.Section) {
    val chosen = section.choices.firstOrNull { it.isOn }?.title
    StardewMenuButton(
        title = MapScreenStrings.menuTitle(section.title, chosen),
        options = section.choices.mapIndexed { index, choice -> StardewMenuOption("$index", choice.title, choice.isOn) },
        // The title says the value, so TalkBack gets no state as well.
        value = null,
        onChoose = { id -> id.toIntOrNull()?.let { section.choices.getOrNull(it) }?.select?.invoke() },
    )
}

private object MapFilterBarMetric {
    /** iOS `StardewFilterBar`'s stack spacing. */
    val rowSpacing = 6.dp
}

/** The map: the zoomable image and its pins (iOS the scroll view, its image view and the pin labels). */
@Composable
private fun MapView(
    state: MapState,
    pins: MapPins,
    imageName: String,
    viewport: MapViewport,
    modifier: Modifier,
) {
    val focus = state.focus
    val bitmap = rememberStardewBitmap(imageName)
    val imageSize = pins.image?.let { Size(it.width.toFloat(), it.height.toFloat()) }
        ?: bitmap?.let { Size(it.width.toFloat(), it.height.toFloat()) }
    val size = viewport.size
    val imageRect = remember(imageSize, size) { fittedRect(imageSize, size) }
    val focusPin = remember(focus, pins) { focus?.let { f -> pins.pins.firstOrNull { it.id == f.pinId } } }
    val currentFocusPin by rememberUpdatedState(focusPin)
    val currentImageSize by rememberUpdatedState(imageSize)
    // A bitmap read after the first layout (a table with no image size) still applies the focus.
    LaunchedEffect(imageRect, focusPin) { viewport.applyFocusOnce(focusPin, imageRect) }
    // iOS rebuilds the pins only on a layer or time change.
    val models = remember(state, state.layers, state.time) { state.pinModels() }
    // Zoom and pan are read only in the draw, the pins' layout and the test hook below, never here: a gesture
    // re-draws and re-places without recomposing the map.
    val rest = rememberRestFrame(bitmap, imageRect, viewport)
    val info by rememberUpdatedState {
        val key = restKey(bitmap, imageRect, viewport)
        MapViewportInfo(viewport.zoom, viewport.pan, viewport.size, imageRect, key != null && rest.value?.key == key)
    }
    Box(
        modifier
            .clipToBounds()
            .onSizeChanged { measured ->
                viewport.resize(measured)
                viewport.applyFocusOnce(currentFocusPin, fittedRect(currentImageSize, measured))
            }
            .semantics {
                testTag = MapScreenMetric.SCROLL_TAG
                mapViewport = { info() }
            }
            .pointerInput(viewport) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    viewport.gesturing = true
                    try {
                        do {
                            val event = awaitPointerEvent()
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                viewport.transform(event.calculateCentroid(useCurrent = false), panChange, zoomChange)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        viewport.gesturing = false
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val frame = rest.value
            if (frame != null && frame.key == restKey(bitmap, imageRect, viewport)) {
                drawImage(
                    image = frame.bitmap,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(frame.bitmap.width, frame.bitmap.height),
                    dstOffset = frame.at,
                    dstSize = IntSize(frame.bitmap.width, frame.bitmap.height),
                    filterQuality = FilterQuality.None,
                    colorFilter = prescaledDrawFilter(null, prescaled = true),
                )
            } else if (bitmap != null) {
                val draw = drawnRect(imageRect, viewport.zoom, viewport.pan)
                if (draw.width > 0 && draw.height > 0) {
                    drawImage(
                        image = bitmap,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(bitmap.width, bitmap.height),
                        dstOffset = draw.topLeft,
                        dstSize = draw.size,
                        filterQuality = FilterQuality.None,
                    )
                }
            }
        }
        models.forEach { model -> MapPinLabel(model, imageRect, viewport) }
    }
}

/**
 * One pin (iOS `makePinView`): a label on the Stardew button fill, its names one per line in the tile role (at most
 * [MapScreenMetric.MAXIMUM_PIN_TEXT_SIZE]), centred on its point; not a control; one TalkBack stop reading the names
 * joined ", ". Placed in the layout phase, so a zoom or pan moves it without recomposing it.
 */
@Composable
private fun MapPinLabel(model: MapPinModel, imageRect: Rect, viewport: MapViewport) {
    val colors = StardewTheme.colors
    Box(
        Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight))
                layout(0, 0) {
                    val point = MapGeometry.pinPoint(
                        Offset(model.x.toFloat(), model.y.toFloat()),
                        MapGeometry.zoomed(imageRect, viewport.zoom),
                    ) - viewport.pan
                    placeable.place((point.x - placeable.width / 2f).roundToInt(), (point.y - placeable.height / 2f).roundToInt())
                }
            }
            .clearAndSetSemantics {
                testTag = MapScreenMetric.pinTag(model.id)
                contentDescription = model.lines.joinToString(", ")
            }
            .background(colors.fillButton, RoundedCornerShape(StardewRadius.card))
            .padding(horizontal = StardewSpace.xs, vertical = StardewSpace.xxs),
    ) {
        Text(
            model.lines.joinToString("\n"),
            style = StardewTheme.textStyle(StardewTextRole.Tile, MapScreenMetric.MAXIMUM_PIN_TEXT_SIZE)
                .copy(color = colors.textOnFill),
            textAlign = TextAlign.Center,
        )
    }
}

/** The image's aspect-fit rect in a viewport of [size], rounded to whole pixels; [Rect.Zero] until both are known. */
internal fun fittedRect(imageSize: Size?, size: IntSize): Rect {
    if (imageSize == null) return Rect.Zero
    val fit = MapGeometry.aspectFitRect(imageSize, Rect(0f, 0f, size.width.toFloat(), size.height.toFloat()))
    if (fit.isEmpty) return Rect.Zero
    val left = fit.left.roundToInt().toFloat()
    val top = fit.top.roundToInt().toFloat()
    return Rect(left, top, left + fit.width.roundToInt(), top + fit.height.roundToInt())
}

/** Where the image is drawn on screen at [zoom] and [pan]: the zoomed rect's whole pixels, less the whole-pixel pan. */
internal fun drawnRect(imageRect: Rect, zoom: Float, pan: Offset): IntRect {
    val left = (imageRect.left * zoom).roundToInt() - pan.x.roundToInt()
    val top = (imageRect.top * zoom).roundToInt() - pan.y.roundToInt()
    return IntRect(
        IntOffset(left, top),
        IntSize((imageRect.width * zoom).roundToInt(), (imageRect.height * zoom).roundToInt()),
    )
}

/**
 * The pixels of [source] (row-major, [sourceWidth] × [sourceHeight]) drawn nearest-neighbour into [draw], cut to a
 * [viewport]-sized window at the origin: the part of a full pre-scale ([StardewArtScaler.scale]) that is on screen,
 * the same pixels, without the full pre-scale's memory (at zoom 8 a 1,080-px-wide phone's full pre-scale is 8,640 px
 * wide). Null when nothing of the image is on screen. The rect is where the pixels go.
 */
internal fun scaledWindow(
    source: IntArray,
    sourceWidth: Int,
    sourceHeight: Int,
    draw: IntRect,
    viewport: IntSize,
): Pair<IntArray, IntRect>? {
    val left = maxOf(0, draw.left)
    val top = maxOf(0, draw.top)
    val right = minOf(viewport.width, draw.right)
    val bottom = minOf(viewport.height, draw.bottom)
    if (right <= left || bottom <= top || draw.width <= 0 || draw.height <= 0) return null
    val columns = StardewArtScaler.sourceIndices(sourceWidth, draw.width)
    val rows = StardewArtScaler.sourceIndices(sourceHeight, draw.height)
    val width = right - left
    val out = IntArray(width * (bottom - top))
    for (y in top until bottom) {
        val from = rows[y - draw.top] * sourceWidth
        val to = (y - top) * width
        for (x in left until right) out[to + x - left] = source[from + columns[x - draw.left]]
    }
    return out to IntRect(left, top, right, bottom)
}

/** What a rest frame was drawn for: the bitmap, the viewport, the fitted rect, the zoom and the whole-pixel pan. */
private data class RestKey(val bitmap: ImageBitmap, val size: IntSize, val imageRect: Rect, val draw: IntRect)

private fun restKey(bitmap: ImageBitmap?, imageRect: Rect, viewport: MapViewport): RestKey? {
    if (bitmap == null || imageRect.isEmpty || viewport.size.width <= 0 || viewport.size.height <= 0) return null
    return RestKey(bitmap, viewport.size, imageRect, drawnRect(imageRect, viewport.zoom, viewport.pan))
}

/** The exact pre-scaled pixels on screen and where they go. */
private class RestFrame(val key: RestKey, val bitmap: ImageBitmap, val at: IntOffset)

/**
 * The rest frame for the current zoom and pan, redone off the main thread whenever they settle (a finger lifts, a
 * focus, a zoom set in code), never while a finger is down; a newer state cancels an older pre-scale. The bitmap's
 * pixels are read once, in that job. Counted as art work ([StardewArtCache.tracked]), so a test's idling check waits for
 * it. Null until the first one is done or when it fails (the Skia draw stays). The key is derived state, so a gesture
 * (a null key throughout) recomposes nothing.
 */
@Composable
private fun rememberRestFrame(bitmap: ImageBitmap?, imageRect: Rect, viewport: MapViewport): State<RestFrame?> {
    val frame = remember { mutableStateOf<RestFrame?>(null) }
    val pixels = remember(bitmap) { lazy { bitmap?.let(::pixelsOf) } }
    val key by remember(bitmap, imageRect, viewport) {
        derivedStateOf { if (viewport.gesturing) null else restKey(bitmap, imageRect, viewport) }
    }
    LaunchedEffect(key, pixels) {
        val wanted = key
        if (wanted == null || frame.value?.key == wanted) return@LaunchedEffect
        StardewArtCache.tracked {
            val made = withContext(Dispatchers.Default) { pixels.value?.let { restFrame(wanted, it) } }
            if (made != null) frame.value = made
        }
    }
    return frame
}

/** The bitmap's pixels as stored (no per-pixel conversion, as [StardewArtScaler.scale]); null when they cannot be read. */
private fun pixelsOf(bitmap: ImageBitmap): Source? = try {
    val android = bitmap.asAndroidBitmap()
    val source = if (android.config == Bitmap.Config.ARGB_8888) android else android.copy(Bitmap.Config.ARGB_8888, false)
    val pixels = IntArray(source.width * source.height)
    source.copyPixelsToBuffer(IntBuffer.wrap(pixels))
    Source(pixels, source)
} catch (error: RuntimeException) {
    null
}

private class Source(val pixels: IntArray, val bitmap: Bitmap)

private fun restFrame(key: RestKey, source: Source): RestFrame? = try {
    val (pixels, rect) = scaledWindow(source.pixels, source.bitmap.width, source.bitmap.height, key.draw, key.size)
        ?: return null
    val colorSpace = source.bitmap.colorSpace
    val out = if (colorSpace != null) {
        Bitmap.createBitmap(rect.width, rect.height, Bitmap.Config.ARGB_8888, source.bitmap.hasAlpha(), colorSpace)
    } else {
        Bitmap.createBitmap(rect.width, rect.height, Bitmap.Config.ARGB_8888)
    }
    out.isPremultiplied = source.bitmap.isPremultiplied
    out.copyPixelsFromBuffer(IntBuffer.wrap(pixels))
    RestFrame(key, out.asImageBitmap(), rect.topLeft)
} catch (error: OutOfMemoryError) {
    null
} catch (error: RuntimeException) {
    null
}
