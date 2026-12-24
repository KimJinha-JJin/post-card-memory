package com.postcardmemory.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.theme.InkDisabled
import com.postcardmemory.ui.theme.InkPrimary
import com.postcardmemory.ui.theme.InkSecondary
import com.postcardmemory.ui.theme.PaperSurface
import com.postcardmemory.ui.theme.SunsetGold
import com.postcardmemory.utils.DoodlePoint
import com.postcardmemory.utils.HandDrawnPatternLimits
import com.postcardmemory.utils.HandDrawnPatternMotif
import com.postcardmemory.utils.HandDrawnPatternRenderer
import com.postcardmemory.utils.PostcardRenderSpec

/** 그리기 칸의 잉크(실제 엽서에서는 배경색 밝기에 맞는 무늬 잉크로 자동으로 바뀐다). */
private val PadInk = Color(0xFF2E2218)
private val PadPaper = Color(0xFFFBF7EF)

/**
 * 157일차 I: 작은 무늬 하나를 그리는 창. 펜 1색·굵기 1종, 한 획 취소·전부 지우기만 있다(모양 자동 보정 없음).
 * 작성 중 그림은 [onDraftChange]로 화면 상태(ViewModel)에 맡겨 창을 닫았다 열어도 이어 그린다.
 * "이번 엽서에만"/"보관하고 쓰기"는 빈 무늬면 누를 수 없다. 입력 한도(획 64·점 2,000)에 닿으면
 * 새 획·점만 더 받지 않고 이미 그린 획은 자르거나 바꾸지 않는다.
 */
@Composable
internal fun HandDrawnPatternDialog(
    draft: HandDrawnPatternMotif?,
    backgroundColorArgb: Long,
    density: Float,
    applying: Boolean,
    onDraftChange: (HandDrawnPatternMotif?) -> Unit,
    onApplyOnce: (HandDrawnPatternMotif) -> Unit,
    onApplyAndKeep: (HandDrawnPatternMotif) -> Unit,
    onDismiss: () -> Unit
) {
    val strokes = remember {
        mutableStateListOf<List<DoodlePoint>>().apply { draft?.strokes?.let { addAll(it) } }
    }
    val current = remember { mutableStateListOf<DoodlePoint>() }
    fun pointCount() = strokes.sumOf { it.size } + current.size
    fun atLimit() = strokes.size >= HandDrawnPatternLimits.MAX_STROKES ||
        pointCount() >= HandDrawnPatternLimits.MAX_POINTS
    fun motif() = HandDrawnPatternMotif(strokes.toList() + listOfNotNull(current.toList().takeIf { it.isNotEmpty() }))
    fun publish() = onDraftChange(HandDrawnPatternMotif(strokes.toList()).takeUnless { it.isEmpty })
    fun finishStroke() {
        if (current.isNotEmpty()) strokes.add(current.toList())
        current.clear()
        publish()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkPrimary,
        shape = RectangleShape,
        title = { Text("무늬 하나 그리기", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                Text(
                    "작은 하트·별·꽃처럼 하나만 그려 줘. 엽서 배경에 반복돼.",
                    fontSize = 13.sp,
                    color = InkSecondary
                )
                Spacer(Modifier.height(10.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clipToBounds()
                        .border(1.dp, Color(0x592E2218), RectangleShape)
                        .pointerInput(Unit) {
                            detectTapGestures { o ->
                                if (atLimit()) return@detectTapGestures
                                strokes.add(listOf(DoodlePoint(o.x / size.width, o.y / size.height).clamped()))
                                publish()
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { o ->
                                    current.clear()
                                    if (!atLimit()) {
                                        current.add(DoodlePoint(o.x / size.width, o.y / size.height).clamped())
                                    }
                                },
                                onDragEnd = { finishStroke() },
                                onDragCancel = { finishStroke() }
                            ) { change, _ ->
                                change.consume()
                                if (current.isEmpty() || pointCount() >= HandDrawnPatternLimits.MAX_POINTS) {
                                    return@detectDragGestures
                                }
                                val p = change.position
                                val next = DoodlePoint(p.x / size.width, p.y / size.height).clamped()
                                val last = current.last()
                                val dx = next.x - last.x
                                val dy = next.y - last.y
                                // 저장 형식과 같은 최소 간격 — 너무 촘촘한 점은 받지 않아 모양은 그대로, 점 수만 줄인다.
                                if (dx * dx + dy * dy >= HandDrawnPatternLimits.MIN_STEP * HandDrawnPatternLimits.MIN_STEP) {
                                    current.add(next)
                                }
                            }
                        }
                ) {
                    drawRect(PadPaper)
                    // 가운데 십자 안내선(아주 옅게). 무늬 크기를 가늠하게 할 뿐 결과에는 안 들어간다.
                    val guide = Color(0x142E2218)
                    drawLine(guide, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1f)
                    drawLine(guide, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1f)
                    val w = 3.dp.toPx()
                    for (s in strokes + listOf(current.toList())) {
                        if (s.size == 1) {
                            drawCircle(PadInk, w / 2f, Offset(s[0].x * size.width, s[0].y * size.height))
                        }
                        for (i in 1 until s.size) {
                            drawLine(
                                PadInk,
                                Offset(s[i - 1].x * size.width, s[i - 1].y * size.height),
                                Offset(s[i].x * size.width, s[i].y * size.height),
                                w,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                // 엽서에 깔렸을 때 모습(같은 렌더러·같은 잉크 규칙)을 그리는 동안 바로 보여 준다.
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clipToBounds()
                ) {
                    drawRect(Color(backgroundColorArgb.toInt()))
                    val m = motif()
                    if (!m.isEmpty) {
                        val scale = size.width / PostcardRenderSpec.LOGICAL_SIZE * 1.6f
                        drawIntoCanvas { c ->
                            val n = c.nativeCanvas
                            n.save()
                            n.scale(scale, scale)
                            HandDrawnPatternRenderer.draw(n, m, backgroundColorArgb, density)
                            n.restore()
                        }
                    }
                }
                if (atLimit()) {
                    Text(
                        "더 그릴 수 있는 양을 다 썼어. 그린 획은 그대로야.",
                        fontSize = 12.sp,
                        color = InkSecondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex)
                            publish()
                        },
                        enabled = !applying
                    ) {
                        Text("한 획 취소", color = InkPrimary, fontSize = 14.sp)
                    }
                    TextButton(
                        onClick = {
                            strokes.clear()
                            current.clear()
                            publish()
                        },
                        enabled = !applying
                    ) {
                        Text("전체 지우기", color = InkPrimary, fontSize = 14.sp)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("닫기", color = InkSecondary, fontWeight = FontWeight.Medium)
            }
        },
        confirmButton = {
            val usable = !motif().isEmpty && !applying
            Row {
                TextButton(onClick = { onApplyOnce(motif()) }, enabled = usable) {
                    Text("이번 엽서에만", color = if (usable) InkPrimary else InkDisabled, fontWeight = FontWeight.Medium)
                }
                TextButton(onClick = { onApplyAndKeep(motif()) }, enabled = usable) {
                    Text("보관하고 쓰기", color = if (usable) SunsetGold else InkDisabled, fontWeight = FontWeight.Bold)
                }
            }
        }
    )
}

private fun DoodlePoint.clamped() = DoodlePoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
