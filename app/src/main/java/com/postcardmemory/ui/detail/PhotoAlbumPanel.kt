package com.postcardmemory.ui.detail

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.R
import com.postcardmemory.data.Postcard
import com.postcardmemory.ui.components.EditorQuietHint
import com.postcardmemory.ui.components.PostcardLayoutStyle
import com.postcardmemory.ui.theme.InkPrimary
import com.postcardmemory.ui.theme.InkSecondary
import com.postcardmemory.ui.theme.PaperSurface
import com.postcardmemory.utils.PostcardRenderSpec
import com.postcardmemory.utils.ResolvedHandDrawnPattern
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** 이보다 낮은 화면에서는 색인 견본을 줄여 도구가 한 화면에 들어오게 한다. */
private const val PHOTO_ALBUM_COMPACT_SCREEN_HEIGHT_DP = 700

/** 끌기·확대가 이어지는 동안 견본 네 장을 다시 그리지 않고, 멈춘 뒤 한 번만 그린다. */
internal const val PHOTO_ALBUM_THUMBNAIL_SETTLE_MS = 220L

/** 견본용 원본의 긴 변. 확대 3배에서도 견본이 뭉개지지 않을 만큼만 들고 있는다. */
private const val PHOTO_ALBUM_THUMBNAIL_SOURCE_PX = 480

/**
 * 171일차: 사진 탭의 크림 종이 사진첩. 위쪽 한 쪽에 크기·블러·실행 취소가 있고, 아래에
 * 레이아웃 네 가지가 색인으로 나란히 달린다. 고른 색인은 위쪽 종이와 한 장으로 이어진다.
 * 쪽이 넘어가는 움직임은 사용자가 거슬린다고 해서 넣지 않는다.
 */
@Composable
internal fun PhotoAlbumPanel(
    selectedLayout: PostcardLayoutStyle,
    onLayoutSelected: (PostcardLayoutStyle) -> Unit,
    thumbnails: Map<PostcardLayoutStyle, ImageBitmap>,
    enabled: Boolean,
    history: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    controls: @Composable ColumnScope.() -> Unit
) {
    val compact = LocalConfiguration.current.screenHeightDp < PHOTO_ALBUM_COMPACT_SCREEN_HEIGHT_DP
    val thumbnailSize = if (compact) 40.dp else 54.dp
    val density = LocalDensity.current
    val labelHeight = with(density) { 11.sp.toDp() * 1.4f }
    val indexHeight = thumbnailSize + labelHeight + if (compact) 11.dp else 15.dp
    val cloth = ImageBitmap.imageResource(R.drawable.editor_canvas_surface)
    val paper by produceState(PhotoAlbumPaper.cached) {
        if (value == null) value = withContext(Dispatchers.Default) { PhotoAlbumPaper.obtain() }
    }
    val layouts = PostcardLayoutStyle.entries

    Column(
        modifier = modifier
            .fillMaxWidth()
            .photoAlbumSheet(
                paper = paper,
                cloth = cloth,
                selectedIndex = layouts.indexOf(selectedLayout),
                indexHeight = indexHeight
            )
            .padding(end = PHOTO_ALBUM_STACK_DP.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 34.dp, end = 14.dp, bottom = if (compact) 0.dp else 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedLayout.label,
                    color = InkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "${layouts.indexOf(selectedLayout) + 1} / ${layouts.size}",
                    color = InkSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = 6.dp).weight(1f)
                )
                history()
            }
            controls()
            EditorQuietHint("엽서를 끌면 위치, 두 손가락은 확대")
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(indexHeight)
                .selectableGroup()
                .alpha(if (enabled) 1f else 0.55f),
            horizontalArrangement = Arrangement.spacedBy(PHOTO_ALBUM_INDEX_GAP_DP.dp)
        ) {
            layouts.forEach { layout ->
                PhotoAlbumIndex(
                    layout = layout,
                    selected = layout == selectedLayout,
                    thumbnail = thumbnails[layout],
                    thumbnailSize = thumbnailSize,
                    compact = compact,
                    enabled = enabled,
                    onClick = { onLayoutSelected(layout) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PhotoAlbumIndex(
    layout: PostcardLayoutStyle,
    selected: Boolean,
    thumbnail: ImageBitmap?,
    thumbnailSize: Dp,
    compact: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(thumbnailSize)
                .drawBehind { drawPhotoAlbumRecess() }
        ) {
            if (thumbnail == null) {
                Box(Modifier.fillMaxSize().drawBehind { drawRect(PaperSurface) })
            } else {
                Image(
                    bitmap = thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
        Text(
            text = layout.label,
            color = if (selected) InkPrimary else PHOTO_ALBUM_INDEX_INK,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 어두운 색인 종이 위에서도 읽히는 보조 잉크. */
internal val PHOTO_ALBUM_INDEX_INK = Color(0xFF4A3D30)

/** 견본 모습을 바꾸는 엽서 값만 모은 열쇠. 블러는 견본 크기에서 구분되지 않아 뺀다. */
internal data class PhotoAlbumThumbnailKey(
    val imagePath: String,
    val message: String,
    val messageFont: String,
    val messageTextScale: Float,
    val capturedAt: Long,
    val dateFormat: String,
    val dateTextScale: Float,
    val backgroundColorArgb: Long,
    val backgroundPattern: String,
    val backgroundPatternDensity: Float,
    val stampPhotoScale: Float,
    val polaroidPhotoScale: Float,
    val stampOffset: Pair<Float, Float>,
    val polaroidOffset: Pair<Float, Float>,
    val tapedFilmOffset: Pair<Float, Float>,
    val stampZoom: Float,
    val polaroidZoom: Float,
    val tapedFilmZoom: Float,
    val borderStyle: String = com.postcardmemory.utils.DEFAULT_BORDER_STYLE,
    val borderTone: String = com.postcardmemory.utils.DEFAULT_BORDER_TONE,
    val borderIntensity: String = com.postcardmemory.utils.DEFAULT_BORDER_INTENSITY
)

internal fun photoAlbumThumbnailKey(postcard: Postcard) = PhotoAlbumThumbnailKey(
    imagePath = postcard.imagePath,
    message = postcard.message,
    messageFont = postcard.messageFont,
    messageTextScale = postcard.messageTextScale,
    capturedAt = postcard.capturedAt,
    dateFormat = postcard.dateFormat,
    dateTextScale = postcard.dateTextScale,
    backgroundColorArgb = postcard.backgroundColorArgb,
    backgroundPattern = postcard.backgroundPattern,
    backgroundPatternDensity = postcard.backgroundPatternDensity,
    stampPhotoScale = postcard.stampPhotoScale,
    polaroidPhotoScale = postcard.polaroidPhotoScale,
    stampOffset = postcard.stampPhotoOffsetX to postcard.stampPhotoOffsetY,
    polaroidOffset = postcard.polaroidPhotoOffsetX to postcard.polaroidPhotoOffsetY,
    tapedFilmOffset = postcard.tapedFilmPhotoOffsetX to postcard.tapedFilmPhotoOffsetY,
    stampZoom = postcard.stampPhotoZoom,
    polaroidZoom = postcard.polaroidPhotoZoom,
    tapedFilmZoom = postcard.tapedFilmPhotoZoom,
    borderStyle = postcard.borderStyle,
    borderTone = postcard.borderTone,
    borderIntensity = postcard.borderIntensity
)

/** 엽서와 같은 렌더러로 견본 한 장을 그린다. 레이아웃만 바꿔 보여 주므로 엽서 값은 건드리지 않는다. */
internal fun renderPhotoAlbumThumbnail(
    source: Bitmap,
    key: PhotoAlbumThumbnailKey,
    layout: PostcardLayoutStyle,
    sizePx: Int,
    handDrawnPattern: ResolvedHandDrawnPattern? = null
): Bitmap {
    val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    PostcardRenderSpec.drawBaseContent(
        canvas = AndroidCanvas(output),
        sourceBitmap = source,
        backgroundColorArgb = key.backgroundColorArgb,
        backgroundPattern = key.backgroundPattern,
        message = key.message,
        messageFont = key.messageFont,
        layoutStyle = layout.name,
        capturedAt = key.capturedAt,
        dateFormat = key.dateFormat,
        targetSize = sizePx.toFloat(),
        messageTextScale = key.messageTextScale,
        dateTextScale = key.dateTextScale,
        backgroundPatternDensity = key.backgroundPatternDensity,
        stampPhotoScale = key.stampPhotoScale,
        polaroidPhotoScale = key.polaroidPhotoScale,
        stampPhotoOffsetX = key.stampOffset.first,
        stampPhotoOffsetY = key.stampOffset.second,
        polaroidPhotoOffsetX = key.polaroidOffset.first,
        polaroidPhotoOffsetY = key.polaroidOffset.second,
        tapedFilmPhotoOffsetX = key.tapedFilmOffset.first,
        tapedFilmPhotoOffsetY = key.tapedFilmOffset.second,
        stampPhotoZoom = key.stampZoom,
        polaroidPhotoZoom = key.polaroidZoom,
        tapedFilmPhotoZoom = key.tapedFilmZoom,
        handDrawnPattern = handDrawnPattern,
        borderStyle = key.borderStyle,
        borderTone = key.borderTone,
        borderIntensity = key.borderIntensity
    )
    return output
}

private fun decodePhotoAlbumSource(imagePath: String): Bitmap? = runCatching {
    val full = PostcardRenderSpec.decodeSourceBitmap(File(imagePath))
    val longSide = max(full.width, full.height)
    if (longSide <= PHOTO_ALBUM_THUMBNAIL_SOURCE_PX) return@runCatching full
    val ratio = PHOTO_ALBUM_THUMBNAIL_SOURCE_PX / longSide.toFloat()
    val small = Bitmap.createScaledBitmap(
        full,
        (full.width * ratio).roundToInt().coerceAtLeast(1),
        (full.height * ratio).roundToInt().coerceAtLeast(1),
        true
    )
    if (small !== full) full.recycle()
    small
}.getOrNull()

/** 견본 네 장. 값이 바뀌는 동안은 앞의 견본을 유지하고 [PHOTO_ALBUM_THUMBNAIL_SETTLE_MS] 멈추면 새로 그린다. */
@Composable
internal fun rememberPhotoAlbumThumbnails(
    postcard: Postcard,
    handDrawnPattern: ResolvedHandDrawnPattern?
): Map<PostcardLayoutStyle, ImageBitmap> {
    val sizePx = with(LocalDensity.current) { 54.dp.roundToPx() }.coerceAtLeast(1)
    val key = photoAlbumThumbnailKey(postcard)
    val source by produceState<Bitmap?>(null, postcard.imagePath) {
        value = withContext(Dispatchers.IO) { decodePhotoAlbumSource(postcard.imagePath) }
    }
    var thumbnails by remember(postcard.imagePath) {
        mutableStateOf(emptyMap<PostcardLayoutStyle, ImageBitmap>())
    }
    LaunchedEffect(source, key, handDrawnPattern, sizePx) {
        val photo = source ?: return@LaunchedEffect
        if (thumbnails.isNotEmpty()) delay(PHOTO_ALBUM_THUMBNAIL_SETTLE_MS)
        thumbnails = withContext(Dispatchers.Default) {
            PostcardLayoutStyle.entries.associateWith { layout ->
                renderPhotoAlbumThumbnail(photo, key, layout, sizePx, handDrawnPattern).asImageBitmap()
            }
        }
    }
    return thumbnails
}
