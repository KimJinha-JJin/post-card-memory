package com.postcardmemory.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.postcardmemory.R
import com.postcardmemory.ui.components.LabelStickerContent
import com.postcardmemory.ui.components.TextStickerContent
import com.postcardmemory.ui.components.EditorTextAction
import com.postcardmemory.ui.theme.GalleryDangerRed
import com.postcardmemory.ui.theme.InkPrimary
import com.postcardmemory.ui.theme.InkSecondary
import com.postcardmemory.ui.theme.PaperSurface
import com.postcardmemory.utils.StashedPhotoSticker
import kotlin.math.roundToInt

private val toolNames = listOf("사진", "텍스트", "라벨")
private val toolImages = listOf(R.drawable.sticker_workspace_photo, R.drawable.sticker_workspace_text, R.drawable.sticker_workspace_label)

/** 도구 그림은 바닥 그림자가 잘리지 않게 둘레 여백을 두고 구웠다. 그만큼 키워 그려야 도구가 제 크기로 보인다. */
private const val TOOL_IMAGE_SCALE = 1.2f

/** 세 도구가 한 줄로 서지 않게, 칸에 남는 높이 안에서 위아래로 조금씩 옮긴다. */
private val toolShifts = listOf(-.3f, .34f, -.12f)

@Composable
internal fun StickerPlacedPickerAction(enabled: Boolean, onClick: () -> Unit) {
    EditorTextAction(text = "붙인 조각", onClick = onClick, enabled = enabled)
}

/** Keeps overlapping postcard decorations reachable without requiring a tap through another one. */
@Composable
internal fun PlacedStickerPicker(
    photos: List<PhotoStickerItem>, texts: List<TextStickerItem>, labels: List<LabelStickerItem>,
    onDismiss: () -> Unit, onChoose: (Int, String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RectangleShape,
        containerColor = PaperSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkPrimary,
        title = { Text("붙인 조각 고르기", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(photos, key = { "p:${it.id}" }) { photo ->
                    Row(Modifier.fillMaxWidth().clickable { onChoose(0, photo.id) }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(photo.displayedUri, contentDescription = "사진 스티커", modifier = Modifier.size(48.dp), contentScale = ContentScale.Fit)
                        Text("사진", Modifier.padding(start = 8.dp))
                    }
                }
                items(texts, key = { "t:${it.id}" }) { text ->
                    Row(Modifier.fillMaxWidth().clickable { onChoose(1, text.id) }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(text.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                items(labels, key = { "l:${it.id}" }) { label ->
                    Row(Modifier.fillMaxWidth().clickable { onChoose(2, label.id) }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        LabelStickerContent(label.text, label.style, 12f, customTapeColorArgb = label.customTapeColorArgb)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기", color = InkSecondary, fontWeight = FontWeight.Medium) } }
    )
}

@Composable
internal fun StickerWorkspace(
    photos: List<StashedPhotoSticker>,
    texts: List<TextStickerItem>,
    labels: List<LabelStickerItem>,
    enabled: Boolean,
    onMake: (Int) -> Unit,
    onPhoto: (StashedPhotoSticker) -> Unit,
    onText: (TextStickerItem) -> Unit,
    onLabel: (LabelStickerItem) -> Unit,
    onRemoveText: (String) -> Unit,
    onRemoveLabel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tall = LocalConfiguration.current.screenHeightDp >= 706
    val deskHeight = if (tall) 165.dp else 122.dp
    val tinHeight = if (tall) 128.dp else 80.dp
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        WorkspaceDesk(deskHeight, enabled, onMake, Modifier.padding(horizontal = 20.dp))
        WorkspaceTin(photos, texts, labels, tinHeight, enabled, onPhoto, onText, onLabel, onRemoveText, onRemoveLabel, Modifier.padding(horizontal = 12.dp))
    }
}

@Composable
private fun WorkspaceDesk(height: Dp, enabled: Boolean, onMake: (Int) -> Unit, modifier: Modifier) {
    val cork = ImageBitmap.imageResource(R.drawable.sticker_workspace_cork)
    val edge = ImageBitmap.imageResource(R.drawable.sticker_workspace_cork_edge)
    Box(modifier.fillMaxWidth().height(height)) {
        Canvas(Modifier.matchParentSize()) {
            val edgeHeight = 5.dp.toPx().roundToInt()
            val w = size.width.roundToInt()
            val h = size.height.roundToInt() - edgeHeight
            val factor = cork.width / 344.dp.toPx()
            // 작업대가 종이 위에 놓인 그림자. 겹쳐 칠해 가장자리로 갈수록 옅어진다.
            for (spread in 3 downTo -2) {
                val e = spread.dp.toPx()
                drawRect(Color(0xFF4B3218), topLeft = Offset(1.dp.toPx() - e, 3.dp.toPx() - e), size = Size(size.width + 2 * e, size.height + 2 * e), alpha = .05f)
            }
            drawImage(cork, srcSize = IntSize((w * factor).roundToInt().coerceIn(1, cork.width), (h * factor).roundToInt().coerceIn(1, cork.height)), dstSize = IntSize(w, h))
            drawImage(edge, srcSize = IntSize((w * factor).roundToInt().coerceIn(1, edge.width), edge.height), dstOffset = IntOffset(0, h), dstSize = IntSize(w, edgeHeight))
            drawRect(Color(0xFFF6E6CB), size = Size(size.width, 1.2.dp.toPx()), alpha = .7f)
        }
        Row(Modifier.fillMaxSize().padding(bottom = 5.dp)) {
            toolNames.forEachIndexed { index, name ->
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable(enabled = enabled) { onMake(index) }.padding(horizontal = 2.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(painterResource(toolImages[index]), contentDescription = "$name 만들기", modifier = Modifier.weight(1f).fillMaxWidth().graphicsLayer {
                        scaleX = TOOL_IMAGE_SCALE
                        scaleY = TOOL_IMAGE_SCALE
                        translationY = toolShifts[index] * (size.height - size.minDimension)
                    }, contentScale = ContentScale.Fit)
                    Text(name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4A2F16), maxLines = 1)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WorkspaceTin(
    photos: List<StashedPhotoSticker>, texts: List<TextStickerItem>, labels: List<LabelStickerItem>,
    height: Dp, enabled: Boolean,
    onPhoto: (StashedPhotoSticker) -> Unit, onText: (TextStickerItem) -> Unit, onLabel: (LabelStickerItem) -> Unit,
    onRemoveText: (String) -> Unit, onRemoveLabel: (String) -> Unit, modifier: Modifier
) {
    val back = ImageBitmap.imageResource(R.drawable.sticker_workspace_tin_back)
    val divider = ImageBitmap.imageResource(R.drawable.sticker_workspace_tin_divider)
    val front = ImageBitmap.imageResource(R.drawable.sticker_workspace_tin_front)
    val twoRows = height == 128.dp
    val frontHeight = if (twoRows) 30.dp else 24.dp
    val rows = if (twoRows) 2 else 1
    var pendingRemoval by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var expanded by rememberSaveable { mutableStateOf<Int?>(null) }
    BoxWithConstraints(modifier.fillMaxWidth().height(height)) {
        val inner = maxWidth - 26.dp
        val widths = List(3) { index ->
            if (expanded == null || inner < 192.dp) inner / 3 else if (expanded == index) inner - 128.dp else 64.dp
        }
        Canvas(Modifier.matchParentSize()) { drawTinPanel(back, 0, (size.height - frontHeight.toPx() + 1.dp.toPx()).roundToInt(), 8.dp.toPx().roundToInt(), 22) }
        Row(Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = frontHeight), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.width(widths[0]).fillMaxHeight().clipToBounds(), contentAlignment = Alignment.Center) {
                if (photos.isEmpty()) EmptyTin("사진") else LazyHorizontalGrid(GridCells.Fixed(rows), modifier = Modifier.fillMaxSize()) {
                    items(photos, key = { it.id }) { photo ->
                        Box(Modifier.width(48.dp).fillMaxHeight().clickable(enabled = enabled) { onPhoto(photo) }, contentAlignment = Alignment.Center) {
                            AsyncImage(photo.displayedFile, contentDescription = "사진 조각", modifier = Modifier.size(42.dp), contentScale = ContentScale.Fit)
                        }
                    }
                }
            }
            Box(Modifier.width(widths[1]).fillMaxHeight().clipToBounds(), contentAlignment = Alignment.Center) {
                if (texts.isEmpty()) EmptyTin("가") else LazyHorizontalGrid(GridCells.Fixed(rows), modifier = Modifier.fillMaxSize()) {
                    items(texts, key = { it.id }) { text ->
                        Box(Modifier.widthIn(min = 44.dp).fillMaxHeight().combinedClickable(enabled = enabled, onClick = { onText(text) }, onLongClick = { pendingRemoval = 1 to text.id }).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                            TextStickerContent(text.text, text.colorArgb, 18f, text.outlineColorArgb)
                        }
                    }
                }
            }
            Box(Modifier.width(widths[2]).fillMaxHeight().clipToBounds(), contentAlignment = Alignment.Center) {
                if (labels.isEmpty()) EmptyTin("라벨") else LazyHorizontalGrid(GridCells.Fixed(rows), modifier = Modifier.fillMaxSize()) {
                    items(labels, key = { it.id }) { label ->
                        Box(Modifier.widthIn(min = 44.dp).fillMaxHeight().combinedClickable(enabled = enabled, onClick = { onLabel(label) }, onLongClick = { pendingRemoval = 2 to label.id }).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                            LabelStickerContent(label.text, label.style, 11f, customTapeColorArgb = label.customTapeColorArgb)
                        }
                    }
                }
            }
        }
        Canvas(Modifier.matchParentSize()) {
            val wall = 8.dp.toPx()
            val d = 5.dp.toPx()
            val y = 6.dp.toPx().roundToInt()
            val h = (size.height - frontHeight.toPx() - y).roundToInt()
            var x = wall
            repeat(2) { i ->
                x += widths[i].toPx()
                drawImage(divider, dstOffset = IntOffset(x.roundToInt(), y), dstSize = IntSize(d.roundToInt(), h))
                x += d
            }
            drawTinPanel(front, (size.height - frontHeight.toPx()).roundToInt(), frontHeight.toPx().roundToInt(), 5.dp.toPx().roundToInt(), 16)
        }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(frontHeight).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(photos.size, texts.size, labels.size).forEachIndexed { i, count ->
                Box(Modifier.width(widths[i]).fillMaxHeight().clickable(enabled = enabled && inner >= 192.dp, onClickLabel = "${toolNames[i]} 칸 넓히기") { expanded = if (expanded == i) null else i }.padding(start = 4.dp), contentAlignment = Alignment.CenterStart) {
                    Text(if (widths[i] < 80.dp) toolNames[i] else "${toolNames[i]}  ${if (count == 0) "비었어" else count}", color = Color(0xFF4A372A), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    pendingRemoval?.let { (kind, id) ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            shape = RectangleShape,
            containerColor = PaperSurface,
            titleContentColor = InkPrimary,
            textContentColor = InkPrimary,
            title = { Text("이 조각을 통에서 뺄까?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
            text = { Text("엽서에 이미 붙인 스티커는 그대로 남아.") },
            confirmButton = {
                TextButton(onClick = { if (kind == 1) onRemoveText(id) else onRemoveLabel(id); pendingRemoval = null }) {
                    Text("빼기", color = GalleryDangerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) { Text("취소", color = InkSecondary, fontWeight = FontWeight.Medium) }
            }
        )
    }
}

@Composable
private fun EmptyTin(text: String) {
    val ink = Color(0xFFFDF5E5)
    if (text == "가") {
        Text(text, color = ink.copy(alpha = .8f), fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
    } else {
        Canvas(Modifier.size(if (text == "사진") 38.dp else 72.dp, 34.dp)) {
            val dash = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
            if (text == "사진") {
                val w = size.width
                val h = size.height
                val shape = Path().apply {
                    moveTo(w * .13f, h * .44f)
                    lineTo(w * .10f, h * .08f)
                    lineTo(w * .38f, h * .25f)
                    lineTo(w * .62f, h * .25f)
                    lineTo(w * .90f, h * .08f)
                    lineTo(w * .87f, h * .44f)
                    quadraticBezierTo(w, h * .92f, w * .50f, h * .92f)
                    quadraticBezierTo(0f, h * .92f, w * .13f, h * .44f)
                    close()
                }
                drawPath(shape, ink, style = dash)
            } else {
                drawRect(ink, topLeft = androidx.compose.ui.geometry.Offset(2.dp.toPx(), 8.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width - 4.dp.toPx(), size.height - 16.dp.toPx()), style = dash)
            }
        }
    }
}

/** Split the raster into horizontally fixed rim strips and a stretchable interior. */
private fun DrawScope.drawTinPanel(image: ImageBitmap, y: Int, height: Int, top: Int, sourceTop: Int) {
    val w = size.width.roundToInt()
    val side = 8.dp.toPx().roundToInt()
    val sx = intArrayOf(0, 30, image.width - 30, image.width)
    val dx = intArrayOf(0, side, w - side, w)
    val sy = intArrayOf(0, sourceTop, image.height)
    val dy = intArrayOf(y, y + top, y + height)
    for (row in 0..1) for (col in 0..2) {
        drawImage(image, srcOffset = IntOffset(sx[col], sy[row]), srcSize = IntSize(sx[col + 1] - sx[col], sy[row + 1] - sy[row]), dstOffset = IntOffset(dx[col], dy[row]), dstSize = IntSize(dx[col + 1] - dx[col], dy[row + 1] - dy[row]))
    }
}
