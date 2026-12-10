package com.postcardmemory.ui.detail

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.postcardmemory.ui.theme.GalleryDangerRed
import com.postcardmemory.ui.theme.InkPrimary
import com.postcardmemory.ui.theme.InkSecondary
import com.postcardmemory.ui.theme.PaperDivider
import com.postcardmemory.ui.theme.PaperField
import com.postcardmemory.ui.theme.PaperSurface
import com.postcardmemory.ui.theme.SunsetGold
import com.postcardmemory.utils.PostcardRenderSpec
import kotlin.math.abs

internal const val LETTER_MAX_LENGTH = 120
internal const val LETTER_EMPTY_HINT = "오늘의 순간을 남겨봐"
internal const val LETTER_PREVIEW_MARGIN = 40f

internal data class LetterScaleOption(val label: String, val scale: Float)

private val LetterScaleSteps = listOf(
    LetterScaleOption("작게", 0.8f),
    LetterScaleOption("보통", 1f),
    LetterScaleOption("크게", 1.25f)
)

internal fun sameLetterScale(a: Float, b: Float): Boolean = abs(a - b) < 0.005f

/** 예전 크기가 세 단계와 다를 때만 '지금 크기'가 맨 앞에 붙는다. */
internal fun letterScaleOptions(savedScale: Float): List<LetterScaleOption> =
    if (LetterScaleSteps.any { sameLetterScale(it.scale, savedScale) }) {
        LetterScaleSteps
    } else {
        listOf(LetterScaleOption("지금 크기", savedScale)) + LetterScaleSteps
    }

/** 사용자가 크기를 직접 바꾼 경우에만 새 값, 아니면 저장된 값을 그대로(반올림 없이) 쓴다. */
internal fun letterScaleToSave(savedScale: Float, picked: Float?): Float =
    if (picked == null || sameLetterScale(picked, savedScale)) savedScale else picked

/** 비우고 저장하면 글귀가 지워진다. */
internal fun letterMessageToSave(draft: String): String =
    if (draft.isBlank()) "" else draft

/** 글귀 작성·수정 창(158일차). 위는 엽서 글귀 판의 확대 미리보기, 아래 버튼은 키보드가 떠도 늘 보인다. */
@Composable
internal fun LetterWriteDialog(
    savedMessage: String,
    savedScale: Float,
    messageFont: String,
    layoutStyle: String,
    saveState: MessageSaveState,
    onSave: (String, Float) -> Unit,
    onClose: () -> Unit
) {
    // Dialog 바깥에서 기억해야 화면이 돌아가도 쓰던 글이 남는다.
    var draft by rememberSaveable { mutableStateOf(savedMessage) }
    var pickedScale by rememberSaveable { mutableStateOf<Float?>(null) }
    val scale = letterScaleToSave(savedScale, pickedScale)
    val changed = draft != savedMessage || scale != savedScale
    val saving = saveState is MessageSaveState.Saving

    Dialog(
        onDismissRequest = { if (!saving) onClose() },
        properties = DialogProperties(
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        LetterWriteFrame(
            draft = draft,
            savedMessage = savedMessage,
            savedScale = savedScale,
            scale = scale,
            messageFont = messageFont,
            layoutStyle = layoutStyle,
            saveState = saveState,
            onDraftChange = { draft = it },
            onPickScale = { pickedScale = it },
            onCancel = { if (!saving) onClose() },
            onTapOutside = { if (!saving && !changed) onClose() },
            onSave = {
                if (!saving) {
                    if (changed) onSave(letterMessageToSave(draft), scale) else onClose()
                }
            }
        )
    }
}

/** 창의 내용. 화면 전체를 차지하며 시스템 바·키보드를 뺀 자리 가운데에 종이를 둔다. */
@Composable
internal fun LetterWriteFrame(
    draft: String,
    savedMessage: String,
    savedScale: Float,
    scale: Float,
    messageFont: String,
    layoutStyle: String,
    saveState: MessageSaveState,
    onDraftChange: (String) -> Unit,
    onPickScale: (Float) -> Unit,
    onCancel: () -> Unit,
    onTapOutside: () -> Unit,
    onSave: () -> Unit
) {
    val saving = saveState is MessageSaveState.Saving
    val focusManager = LocalFocusManager.current
    val reducedMotion = rememberEditorToolbarReducedMotion()
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enter.animateTo(1f, tween(if (reducedMotion) 0 else 220, easing = FastOutSlowInEasing))
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(onTapOutside) {
                detectTapGestures {
                    focusManager.clearFocus()
                    onTapOutside()
                }
            }
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .testTag("letterWrite")
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = enter.value
                    translationY = 22.dp.toPx() * (1f - enter.value)
                }
                .background(PaperSurface, RectangleShape)
                // 종이 안쪽을 누른 것은 바깥 누름이 아니다.
                .pointerInput(Unit) { detectTapGestures { } }
        ) {
            LetterPreview(
                message = draft,
                messageFont = messageFont,
                layoutStyle = layoutStyle,
                scale = scale,
                modifier = Modifier
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp)
                    .fillMaxWidth()
            )
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .selectableGroup()
                ) {
                    letterScaleOptions(savedScale).forEach { option ->
                        LetterScaleChoice(
                            option = option,
                            selected = sameLetterScale(option.scale, scale),
                            enabled = !saving,
                            onSelect = { onPickScale(option.scale) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= LETTER_MAX_LENGTH) onDraftChange(it) },
                    enabled = !saving,
                    minLines = 3,
                    maxLines = 5,
                    shape = RectangleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = PaperField,
                        unfocusedContainerColor = PaperField,
                        disabledContainerColor = PaperField,
                        focusedBorderColor = SunsetGold,
                        unfocusedBorderColor = PaperDivider,
                        disabledBorderColor = PaperDivider,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                        disabledTextColor = InkSecondary,
                        cursorColor = SunsetGold
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .semantics { contentDescription = "글귀" }
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 8.dp)
                ) {
                    Text(
                        text = if (savedMessage.isNotBlank() && draft.isBlank()) "이대로 저장하면 글귀가 지워져." else "",
                        color = InkSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${draft.length} / $LETTER_MAX_LENGTH",
                        color = InkSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            if (saveState is MessageSaveState.Error) {
                Text(
                    text = "글귀를 저장하지 못했어. 다시 눌러줘.",
                    color = GalleryDangerRed,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier
                    .testTag("letterActions")
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
            ) {
                TextButton(
                    onClick = onCancel,
                    enabled = !saving,
                    shape = RectangleShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("취소", color = InkSecondary, fontWeight = FontWeight.Medium)
                }
                TextButton(
                    onClick = onSave,
                    enabled = !saving,
                    shape = RectangleShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (saving) "저장 중…" else "저장",
                        color = if (saving) InkSecondary else SunsetGold,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/** 엽서의 글귀 판만 같은 렌더러로 확대해 그린다 — 줄바꿈과 … 위치가 엽서와 같다. */
@Composable
internal fun LetterPreview(
    message: String,
    messageFont: String,
    layoutStyle: String,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val panel = remember(layoutStyle) { PostcardRenderSpec.messagePanelFor(layoutStyle) }
    val logicalWidth = panel.width() + LETTER_PREVIEW_MARGIN * 2
    val logicalHeight = panel.height() + LETTER_PREVIEW_MARGIN * 2
    Canvas(
        modifier
            .aspectRatio(logicalWidth / logicalHeight)
            .semantics { contentDescription = "엽서에 보일 글귀 미리보기" }
    ) {
        drawRect(Color(0xFFEFE5D3))
        drawIntoCanvas { composeCanvas ->
            val canvas = composeCanvas.nativeCanvas
            val ratio = size.width / logicalWidth
            val checkpoint = canvas.save()
            canvas.scale(ratio, ratio)
            canvas.translate(LETTER_PREVIEW_MARGIN - panel.left, LETTER_PREVIEW_MARGIN - panel.top)
            val empty = message.isBlank()
            // 빈 글귀의 예시 문구는 흐리게만 보이고 저장되지 않는다.
            if (empty) {
                canvas.saveLayerAlpha(
                    panel.left - LETTER_PREVIEW_MARGIN,
                    panel.top - LETTER_PREVIEW_MARGIN,
                    panel.right + LETTER_PREVIEW_MARGIN,
                    panel.bottom + LETTER_PREVIEW_MARGIN,
                    92
                )
            }
            PostcardRenderSpec.drawMessagePanel(
                canvas = canvas,
                message = if (empty) LETTER_EMPTY_HINT else message,
                messageFont = messageFont,
                layoutStyle = layoutStyle,
                messageTextScale = scale
            )
            canvas.restoreToCount(checkpoint)
        }
    }
}

@Composable
private fun LetterScaleChoice(
    option: LetterScaleOption,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ink = if (selected) InkPrimary else InkSecondary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
        modifier = modifier
            .heightIn(min = 60.dp)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onSelect
            )
            .padding(bottom = 6.dp)
    ) {
        Box(Modifier.height(34.dp), contentAlignment = Alignment.BottomCenter) {
            // 글자 크기 견본은 시스템 글꼴 크기와 무관하게 서로의 비율만 보여준다.
            Text("가", color = ink, fontFamily = FontFamily.Serif, fontSize = fixedSp(22.dp * option.scale))
        }
        Text(
            text = option.label,
            color = ink,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            modifier = Modifier
                .drawBehind {
                    if (selected) {
                        drawLine(
                            InkPrimary,
                            Offset(0f, size.height),
                            Offset(size.width, size.height),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }
                .padding(horizontal = 2.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun fixedSp(size: Dp) = with(LocalDensity.current) { size.toSp() }
