package com.postcardmemory.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.components.EditorActionDivider
import com.postcardmemory.ui.components.EditorFlatPresetTile
import com.postcardmemory.ui.components.EditorQuietHint
import com.postcardmemory.ui.components.EditorTextAction
import com.postcardmemory.ui.components.EditorUndoRedoButtons
import com.postcardmemory.ui.components.LABEL_STICKER_BASE_FONT_SIZE_SP
import com.postcardmemory.ui.components.LabelStickerContent
import com.postcardmemory.ui.fandeck.ColorFanDeckRow
import com.postcardmemory.ui.theme.BrutalBlack
import com.postcardmemory.ui.theme.GalleryDangerRed
import com.postcardmemory.ui.theme.GraphiteAccent
import com.postcardmemory.ui.theme.InkDisabled
import com.postcardmemory.ui.theme.InkPrimary
import com.postcardmemory.ui.theme.InkSecondary
import com.postcardmemory.ui.theme.PaperDivider
import com.postcardmemory.ui.theme.PaperField
import com.postcardmemory.ui.theme.PaperSurface
import com.postcardmemory.ui.theme.SunsetGold

/** 목록 칩에서 쓰는 축소 글자 크기. 실제로 붙는 라벨은 항상 기본 크기로 만들어진다. */
private const val LABEL_STICKER_CHIP_FONT_SIZE_SP = 11f

/** 문구를 아직 한 글자도 넣지 않았을 때 미리보기에 띄우는 예시. 실제로 저장되지는 않는다. */
private const val LABEL_STICKER_PREVIEW_PLACEHOLDER = "LABEL"

/**
 * "스티커" 탭 안에 있는 라벨 스티커 전용 섹션. 사진 스티커·텍스트 스티커
 * 패널 아래에 이어 붙는 세 번째 섹션으로, 하단 탭을 새로 늘리지 않는다는
 * 기존 방침(TextStickerPickerPanel과 동일)을 따른다.
 *
 * 텍스트 스티커 패널과 달리 글자색·테두리색·자유색 진입점이 없다.
 * 사용자가 정하는 것은 문구와 테이프 종류 두 가지뿐이고, 나머지는 라벨
 * 렌더 규칙이 결정한다 — 자유도를 줄이는 것이 이 기능의 정체성이다.
 */
@Composable
fun LabelStickerPickerPanel(
    labelStickers: List<LabelStickerItem>,
    selectedLabelStickerId: String?,
    onSelectLabelSticker: (String) -> Unit,
    onAddLabelSticker: (
        text: String,
        style: LabelTapeStyle,
        customTapeColorArgb: Long?
    ) -> Unit,
    onEditLabelSticker: (
        id: String,
        text: String,
        style: LabelTapeStyle,
        customTapeColorArgb: Long?
    ) -> Unit,
    onDeleteLabelSticker: (String) -> Unit,
    onUndoLabelSticker: () -> Unit,
    onRedoLabelSticker: () -> Unit,
    canUndoLabelSticker: Boolean,
    canRedoLabelSticker: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    isPlaceAiming: Boolean = false,
    onPlaceLabelSticker: () -> Unit = {},
    onCancelPlaceAim: () -> Unit = {},
    workspaceMode: Boolean = false,
    workspacePicker: (@Composable () -> Unit)? = null,
    openCreateRequest: Boolean = false,
    onCreateOpened: () -> Unit = {},
    onStashSticker: ((String) -> Unit)? = null
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }

    LaunchedEffect(openCreateRequest) {
        if (openCreateRequest) {
            showCreateDialog = true
            onCreateOpened()
        }
    }

    val selectedLabelSticker =
        labelStickers.find { it.id == selectedLabelStickerId }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy((-4).dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (workspaceMode && !isPlaceAiming) {
                Row(Modifier.weight(1f)) { workspacePicker?.invoke() }
            }

            EditorUndoRedoButtons(
                canUndo = canUndoLabelSticker,
                canRedo = canRedoLabelSticker,
                onUndo = onUndoLabelSticker,
                onRedo = onRedoLabelSticker,
                enabled = enabled && !isPlaceAiming,
                undoContentDescription = "실행 취소",
                redoContentDescription = "다시 실행"
            )

            if (!workspaceMode) Text(
                text = "${labelStickers.size}개",
                color = GraphiteAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // 171일차: 선택한 조각의 동작은 사진·텍스트·라벨 모두 윗줄 바로 아래 한 줄에 둔다.
        // '붙인 조각'·되돌리기와 같은 줄에 넣으면 좁은 폭에서 '삭제'가 화면 밖으로 밀린다.
        if (selectedLabelSticker != null && !isPlaceAiming) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorTextAction(
                    text = "편집",
                    onClick = { showEditDialog = true },
                    enabled = enabled
                )

                EditorActionDivider()

                if (onStashSticker != null) {
                    EditorTextAction(text = "통에 넣기", onClick = { onStashSticker(selectedLabelSticker.id) }, enabled = enabled)
                    EditorActionDivider()
                }

                EditorTextAction(
                    text = "삭제",
                    onClick = { onDeleteLabelSticker(selectedLabelSticker.id) },
                    enabled = enabled,
                    contentColor = GalleryDangerRed
                )
            }
        }

        if (!workspaceMode || isPlaceAiming) Spacer(modifier = Modifier.height(12.dp))

        // 새 라벨을 엽서 위 +로 자리 잡는 동안에는 목록 대신 안내 한 줄과
        // `취소 | 붙이기`만 둔다(사진 스티커·도장 조준과 같은 문법). 라벨은 붙인 뒤에도
        // 크기를 바꾸지 않으므로 안내도 자리·각도만 말한다.
        if (isPlaceAiming) {
            EditorQuietHint(
                text = "엽서를 눌러 자리를 고르고, 두 손가락으로 돌려봐."
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                EditorTextAction(
                    text = "취소",
                    onClick = onCancelPlaceAim,
                    enabled = enabled
                )

                EditorActionDivider()

                EditorTextAction(
                    text = "붙이기",
                    onClick = onPlaceLabelSticker,
                    enabled = enabled
                )
            }
            return@Column
        }

        if (!workspaceMode) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            labelStickers.forEach { labelSticker ->
                val isSelected = labelSticker.id == selectedLabelStickerId

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 목록 칩 자체를 진짜 라벨로 그린다 — 글자만 나열하는
                    // 텍스트 스티커 목록과 한눈에 구분된다.
                    Box(
                        modifier = Modifier
                            .clickable(enabled = enabled) {
                                onSelectLabelSticker(labelSticker.id)
                            }
                            .padding(vertical = 6.dp)
                    ) {
                        LabelStickerContent(
                            text = labelSticker.text,
                            style = labelSticker.style,
                            fontSizeSp = LABEL_STICKER_CHIP_FONT_SIZE_SP,
                            customTapeColorArgb = labelSticker.customTapeColorArgb
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Box(
                        modifier = Modifier
                            .height(2.dp)
                            .width(24.dp)
                            .background(
                                color = if (isSelected) SunsetGold else Color.Transparent,
                                shape = RoundedCornerShape(1.dp)
                            )
                    )
                }
            }

            EditorFlatPresetTile(
                onClick = { showCreateDialog = true },
                enabled = enabled,
                previewModifier = Modifier.size(56.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = GraphiteAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "추가",
                        color = BrutalBlack,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        }

        if (selectedLabelSticker == null && !workspaceMode && labelStickers.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))

            EditorQuietHint(
                text = "편집할 라벨을 선택해."
            )
        }
    }

    if (showCreateDialog) {
        LabelStickerCreateDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { text, style, customTapeColorArgb ->
                onAddLabelSticker(text, style, customTapeColorArgb)
                showCreateDialog = false
            }
        )
    }

    if (showEditDialog && selectedLabelSticker != null) {
        LabelStickerEditDialog(
            initialText = selectedLabelSticker.text,
            initialStyle = selectedLabelSticker.style,
            initialCustomTapeColorArgb = selectedLabelSticker.customTapeColorArgb,
            enabled = enabled,
            onDismiss = { showEditDialog = false },
            onConfirm = { text, style, customTapeColorArgb ->
                onEditLabelSticker(
                    selectedLabelSticker.id,
                    text,
                    style,
                    customTapeColorArgb
                )
                showEditDialog = false
            }
        )
    }
}

/**
 * 62일차: 프리셋 테이프 조각 나열을 없애고, 기존 배경색·텍스트 스티커
 * 자유색에서 쓰던 PostcardCustomColorPicker를 바로 펼쳐서 테이프 색을
 * 고르게 한다(새 피커를 만들지 않는다). 아직 CUSTOM으로 바꾸기 전이라면
 * 지금 붙어 있는 프리셋 색에서 출발해, 피커를 열자마자 엉뚱한 색이 잡혀
 * 있지 않게 한다 — 프리셋으로 저장된 기존 라벨을 다시 열었을 때도 동일하게
 * 적용돼 current color가 항상 정확히 복원된다.
 */
@Composable
private fun LabelTapeStyleRow(
    selectedStyle: LabelTapeStyle,
    customTapeColorArgb: Long?,
    enabled: Boolean,
    onTapeChanged: (style: LabelTapeStyle, customTapeColorArgb: Long?) -> Unit
) {
    // 160일차: HSV 피커 대신 공통 색 견본집(팬덱). 견본을 고르면 기존과 같이 CUSTOM + 정확한 ARGB.
    // 다만 창을 열 때의 테이프 색과 같은 색(표지의 "처음" 포함)을 다시 고르면, 프리셋 라벨이
    // CUSTOM으로 바뀌어 가장자리 표현이 달라지지 않게 창을 열 때의 스타일 그대로 되돌린다.
    val initialStyle = remember { selectedStyle }
    val initialCustom = remember { customTapeColorArgb }
    val initialBase = remember {
        labelTapePalette(style = initialStyle, customTapeColorArgb = initialCustom).baseColorArgb
    }
    ColorFanDeckRow(
        title = "테이프 색",
        colorArgb =
            labelTapePalette(
                style = selectedStyle,
                customTapeColorArgb = customTapeColorArgb
            ).baseColorArgb,
        enabled = enabled,
        initialColorArgb = initialBase,
        onColorSelected = { argb ->
            if (argb == initialBase) {
                onTapeChanged(initialStyle, initialCustom)
            } else {
                onTapeChanged(LabelTapeStyle.CUSTOM, argb)
            }
        },
        previewThroughSelection = true
    )
}

/**
 * "라벨 뽑기" 진입 시 뜨는 생성 다이얼로그. 입력창부터 띄우는 텍스트 스티커
 * 다이얼로그와 달리, 맨 위에 지금 뽑히는 라벨을 실물 크기 감각으로 먼저
 * 보여주고 그 아래에서 문구와 테이프를 정한다 — 글을 쓰는 것이 아니라
 * 물건 하나를 만들어 내는 흐름이다. 테이프 선택은 EditDialog와 동일하게
 * LabelTapeStyleRow를 재사용해 프리셋뿐 아니라 기타(커스텀) 색상도 생성
 * 시점에 바로 고를 수 있다.
 *
 * 입력값은 저장 여부 판단(isBlank)에만 쓰고 실제 저장 문자열은 trim하지
 * 않는다(텍스트 스티커와 동일 정책). 다만 개행과 탭은 줄·필드 단위로 읽는
 * 저장 형식과 충돌하므로 입력 자체를 받지 않는다.
 */
@Composable
private fun LabelStickerCreateDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        text: String,
        style: LabelTapeStyle,
        customTapeColorArgb: Long?
    ) -> Unit
) {
    var textDraft by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf(LabelTapeStyle.BLACK) }
    var customTapeColorArgb by remember { mutableStateOf<Long?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkPrimary,
        shape = RectangleShape,
        title = {
            Text(
                text = "라벨 뽑기",
                color = InkPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column {
                // 긴 문구를 넣어도 미리보기가 잘리지 않도록 가로 스크롤을 둔다 —
                // 라벨 폭이 문구에 따라 늘어나는 것 자체를 여기서 확인해야 한다.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LabelStickerContent(
                        text = textDraft.ifBlank { LABEL_STICKER_PREVIEW_PLACEHOLDER },
                        style = selectedStyle,
                        // 축소하지 않고 실제로 붙을 크기 그대로 보여준다.
                        fontSizeSp = LABEL_STICKER_BASE_FONT_SIZE_SP,
                        customTapeColorArgb = customTapeColorArgb
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { newValue ->
                        if (
                            newValue.length <= LABEL_STICKER_MAX_LENGTH &&
                            !newValue.contains('\n') &&
                            !newValue.contains('\t')
                        ) {
                            textDraft = newValue
                        }
                    },
                    placeholder = {
                        Text("SUMMER")
                    },
                    singleLine = true,
                    shape = RectangleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = PaperField,
                        unfocusedContainerColor = PaperField,
                        focusedBorderColor = SunsetGold,
                        unfocusedBorderColor = PaperDivider,
                        focusedLabelColor = SunsetGold,
                        unfocusedLabelColor = InkSecondary,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                        focusedPlaceholderColor = InkSecondary,
                        unfocusedPlaceholderColor = InkSecondary,
                        cursorColor = SunsetGold
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "${textDraft.length} / $LABEL_STICKER_MAX_LENGTH · 짧은 한 줄만 들어가.",
                    color = InkSecondary,
                    fontSize = 11.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                LabelTapeStyleRow(
                    selectedStyle = selectedStyle,
                    customTapeColorArgb = customTapeColorArgb,
                    enabled = true,
                    onTapeChanged = { style, custom ->
                        selectedStyle = style
                        customTapeColorArgb = custom
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = textDraft.isNotBlank(),
                onClick = {
                    onConfirm(textDraft, selectedStyle, customTapeColorArgb)
                }
            ) {
                Text(
                    text = "추가",
                    color = if (textDraft.isNotBlank()) SunsetGold else InkDisabled,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "취소",
                    color = InkSecondary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    )
}

/**
 * 이미 뽑은 라벨의 문구·테이프 색/스타일을 한 창에서 고쳐 쓰는 Dialog.
 * 위치·회전은 여기서 건드리지 않고, 저장을 눌렀을 때만 호출부가 동일 id에
 * text/style/customTapeColorArgb를 한 번에 반영한다. 테이프 선택 UI는
 * 기존 하단 Property가 쓰던 LabelTapeStyleRow를 그대로 재사용하되, 값의
 * 출처만 ViewModel에서 이 Dialog의 local state로 바꿨다.
 */
@Composable
private fun LabelStickerEditDialog(
    initialText: String,
    initialStyle: LabelTapeStyle,
    initialCustomTapeColorArgb: Long?,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        text: String,
        style: LabelTapeStyle,
        customTapeColorArgb: Long?
    ) -> Unit
) {
    var textDraft by remember { mutableStateOf(initialText) }
    var styleDraft by remember { mutableStateOf(initialStyle) }
    var customTapeColorArgbDraft by remember {
        mutableStateOf(initialCustomTapeColorArgb)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkPrimary,
        shape = RectangleShape,
        title = {
            Text(
                text = "라벨 편집",
                color = InkPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LabelStickerContent(
                        text = textDraft.ifBlank { LABEL_STICKER_PREVIEW_PLACEHOLDER },
                        style = styleDraft,
                        fontSizeSp = LABEL_STICKER_BASE_FONT_SIZE_SP,
                        customTapeColorArgb = customTapeColorArgbDraft
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { newValue ->
                        if (
                            newValue.length <= LABEL_STICKER_MAX_LENGTH &&
                            !newValue.contains('\n') &&
                            !newValue.contains('\t')
                        ) {
                            textDraft = newValue
                        }
                    },
                    placeholder = {
                        Text("SUMMER")
                    },
                    singleLine = true,
                    shape = RectangleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = PaperField,
                        unfocusedContainerColor = PaperField,
                        focusedBorderColor = SunsetGold,
                        unfocusedBorderColor = PaperDivider,
                        focusedLabelColor = SunsetGold,
                        unfocusedLabelColor = InkSecondary,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                        focusedPlaceholderColor = InkSecondary,
                        unfocusedPlaceholderColor = InkSecondary,
                        cursorColor = SunsetGold
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "${textDraft.length} / $LABEL_STICKER_MAX_LENGTH · 짧은 한 줄만 들어가.",
                    color = InkSecondary,
                    fontSize = 11.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                LabelTapeStyleRow(
                    selectedStyle = styleDraft,
                    customTapeColorArgb = customTapeColorArgbDraft,
                    enabled = enabled,
                    onTapeChanged = { style, custom ->
                        styleDraft = style
                        customTapeColorArgbDraft = custom
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = textDraft.isNotBlank(),
                onClick = {
                    onConfirm(textDraft, styleDraft, customTapeColorArgbDraft)
                }
            ) {
                Text(
                    text = "저장",
                    color = if (textDraft.isNotBlank()) SunsetGold else InkDisabled,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "취소",
                    color = InkSecondary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    )
}
