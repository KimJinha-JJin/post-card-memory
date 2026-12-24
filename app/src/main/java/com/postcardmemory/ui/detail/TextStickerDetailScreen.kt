package com.postcardmemory.ui.detail

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.components.EditorActionDivider
import com.postcardmemory.ui.components.EditorFlatPresetTile
import com.postcardmemory.ui.components.EditorQuietHint
import com.postcardmemory.ui.components.EditorTextAction
import com.postcardmemory.ui.components.EditorUndoRedoButtons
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
import com.postcardmemory.ui.theme.textStickerOutlineColors

/** 텍스트 스티커 문구의 최대 길이. surrogate pair를 자르지 않도록 잘라내지 않고, 초과분은 아예 반영하지 않는다. */
const val TEXT_STICKER_MAX_LENGTH = 50

/**
 * "스티커" 탭 안에 있는 텍스트 스티커 전용 섹션. 기존 사진 스티커 패널과
 * 나란히 놓이되 완전히 독립된 목록/선택 상태를 다룬다. 새 하단 탭을
 * 만들지 않는다는 요구에 따라, PhotoStickerPickerPanel 밑에 이어 붙이는
 * 두 번째 섹션으로 둔다.
 */
@Composable
fun TextStickerPickerPanel(
    textStickers: List<TextStickerItem>,
    selectedTextStickerId: String?,
    onSelectTextSticker: (String) -> Unit,
    onAddTextSticker: (text: String, colorArgb: Long, outlineColorArgb: Long) -> Unit,
    onEditTextSticker: (
        id: String,
        text: String,
        colorArgb: Long,
        outlineColorArgb: Long
    ) -> Unit,
    onDeleteTextSticker: (String) -> Unit,
    onUndoTextSticker: () -> Unit,
    onRedoTextSticker: () -> Unit,
    canUndoTextSticker: Boolean,
    canRedoTextSticker: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    isPlaceAiming: Boolean = false,
    onPlaceTextSticker: () -> Unit = {},
    onCancelPlaceAim: () -> Unit = {},
    workspaceMode: Boolean = false,
    workspacePicker: (@Composable () -> Unit)? = null,
    openCreateRequest: Boolean = false,
    onCreateOpened: () -> Unit = {},
    onStashSticker: ((String) -> Unit)? = null
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }

    LaunchedEffect(openCreateRequest) {
        if (openCreateRequest) {
            showAddDialog = true
            onCreateOpened()
        }
    }

    val selectedTextSticker =
        textStickers.find { it.id == selectedTextStickerId }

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
                canUndo = canUndoTextSticker,
                canRedo = canRedoTextSticker,
                onUndo = onUndoTextSticker,
                onRedo = onRedoTextSticker,
                enabled = enabled && !isPlaceAiming,
                undoContentDescription = "실행 취소",
                redoContentDescription = "다시 실행"
            )

            if (!workspaceMode) Text(
                text = "${textStickers.size}개",
                color = GraphiteAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // 171일차: 선택한 조각의 동작은 사진·텍스트·라벨 모두 윗줄 바로 아래 한 줄에 둔다.
        // '붙인 조각'·되돌리기와 같은 줄에 넣으면 좁은 폭에서 '삭제'가 화면 밖으로 밀린다.
        if (selectedTextSticker != null && !isPlaceAiming) {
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
                    EditorTextAction(text = "통에 넣기", onClick = { onStashSticker(selectedTextSticker.id) }, enabled = enabled)
                    EditorActionDivider()
                }

                EditorTextAction(
                    text = "삭제",
                    onClick = { onDeleteTextSticker(selectedTextSticker.id) },
                    enabled = enabled,
                    contentColor = GalleryDangerRed
                )
            }
        }

        if (!workspaceMode || isPlaceAiming) Spacer(modifier = Modifier.height(12.dp))

        // 새 글자를 엽서 위 +로 자리 잡는 동안에는 목록 대신 안내 한 줄과
        // `취소 | 붙이기`만 둔다(사진·라벨 스티커 조준과 같은 문법, 손 연출은 없음).
        if (isPlaceAiming) {
            EditorQuietHint(
                text = "엽서를 눌러 자리를 고르고, 두 손가락으로 돌리거나 크기를 바꿔봐."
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
                    onClick = onPlaceTextSticker,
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
            verticalAlignment = Alignment.Top
        ) {
            textStickers.forEach { sticker ->
                val isSelected = sticker.id == selectedTextStickerId

                EditorFlatPresetTile(
                    onClick = { onSelectTextSticker(sticker.id) },
                    enabled = enabled,
                    previewModifier = Modifier
                        .heightIn(min = 56.dp)
                        .widthIn(min = 56.dp, max = 96.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    selected = isSelected
                ) {
                    Text(
                        text = sticker.text,
                        color = Color(sticker.colorArgb),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            EditorFlatPresetTile(
                onClick = { showAddDialog = true },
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

        if (selectedTextSticker == null && !workspaceMode && textStickers.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))

            EditorQuietHint(
                text = "편집할 텍스트 스티커를 선택해."
            )
        }
    }

    if (showAddDialog) {
        TextStickerAddDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { text, colorArgb, outlineColorArgb ->
                onAddTextSticker(text, colorArgb, outlineColorArgb)
                showAddDialog = false
            }
        )
    }

    if (showEditDialog && selectedTextSticker != null) {
        TextStickerEditDialog(
            initialText = selectedTextSticker.text,
            initialOutlineColorArgb = selectedTextSticker.outlineColorArgb,
            enabled = enabled,
            onDismiss = { showEditDialog = false },
            onConfirm = { text, colorArgb, outlineColorArgb ->
                onEditTextSticker(
                    selectedTextSticker.id,
                    text,
                    colorArgb,
                    outlineColorArgb
                )
                showEditDialog = false
            }
        )
    }
}

/**
 * 62일차: 프리셋 스와치를 없애고 기존 배경색 편집에서 쓰던
 * PostcardCustomColorPicker(hue/채도-명도)를 바로 펼쳐서 보여준다. 글자색·
 * 테두리색 두 곳에서 동일한 구조를 쓰므로 하나로 묶는다.
 *
 * PostcardCustomColorPicker 자신이 selectedColorArgb를 그대로 받아 "선택한
 * 색상" 표시에 쓰므로, 프리셋 목록 소속 여부와 무관하게 현재 색이 항상
 * 정확히 표시된다.
 */
@Composable
private fun TextStickerColorPickerSection(
    title: String,
    selectedColorArgb: Long,
    enabled: Boolean,
    onColorSelected: (Long) -> Unit
) {
    // 160일차: HSV 피커 대신 공통 색 견본집(팬덱). 고른 정확한 ARGB를 이 창의 초안으로 넘기는 것은 그대로다.
    ColorFanDeckRow(
        title = title,
        colorArgb = selectedColorArgb,
        enabled = enabled,
        onColorSelected = onColorSelected,
        previewThroughSelection = true
    )
}

/**
 * "추가" 타일 진입 시 뜨는 입력 다이얼로그. 기존 "글귀 남기기" AlertDialog와
 * 동일한 스타일(PaperSurface/PaperField/SunsetGold)을 따른다. 사용자는
 * 테두리색만 고르고(프리셋+기타, TextStickerColorPickerSection 재사용), 글자
 * 채움색은 라벨의 테이프→문자색과 동일한 규칙(labelStickerTextColorArgbFor)으로
 * 테두리색의 밝기에서 자동으로 골라 항상 잘 읽히게 한다 — 글자색을 따로
 * 고르게 하지 않는다.
 *
 * 입력값은 저장 여부 판단(isBlank)에만 쓰이고, 실제로 저장하는 문자열은
 * trim하지 않는다 — 앞뒤 공백도 사용자가 입력한 표현의 일부일 수 있다.
 */
@Composable
private fun TextStickerAddDialog(
    onDismiss: () -> Unit,
    onConfirm: (text: String, colorArgb: Long, outlineColorArgb: Long) -> Unit
) {
    var textDraft by remember { mutableStateOf("") }
    var outlineColorArgbDraft by remember {
        mutableStateOf(
            textStickerOutlineColors.first().toArgb().toLong() and 0xFFFFFFFFL
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkPrimary,
        shape = RectangleShape,
        title = {
            Text(
                text = "텍스트 스티커",
                color = InkPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column {
                Text(
                    text = "붙이고 싶은 말을 적어봐.",
                    color = InkSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { newValue ->
                        if (
                            newValue.length <= TEXT_STICKER_MAX_LENGTH &&
                            !newValue.contains('\n')
                        ) {
                            textDraft = newValue
                        }
                    },
                    placeholder = {
                        Text("( ˶ˆᗜˆ˵ )")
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

                Spacer(modifier = Modifier.height(16.dp))

                TextStickerColorPickerSection(
                    title = "테두리색",
                    selectedColorArgb = outlineColorArgbDraft,
                    enabled = true,
                    onColorSelected = { outlineColorArgb ->
                        outlineColorArgbDraft = outlineColorArgb
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = textDraft.isNotBlank(),
                onClick = {
                    onConfirm(
                        textDraft,
                        labelStickerTextColorArgbFor(outlineColorArgbDraft),
                        outlineColorArgbDraft
                    )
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
 * 이미 붙여놓은 텍스트 스티커의 문구·테두리색을 한 창에서 고쳐 쓰는 Dialog.
 * 위치·크기·회전은 여기서 건드리지 않고, 저장을 눌렀을 때만 호출부가 동일
 * id에 text/colorArgb/outlineColorArgb를 한 번에 반영한다. 글자 채움색은
 * 사용자가 고르지 않고 라벨의 테이프→문자색과 동일한 규칙
 * (labelStickerTextColorArgbFor)으로 테두리색의 밝기에서 자동으로 정해진다.
 * 색상 선택 UI는 기존 하단 Property가 쓰던 TextStickerColorPickerSection을
 * 그대로 재사용하되, 값의 출처만 ViewModel에서 이 Dialog의 local state로
 * 바꿨다 — PostcardCustomColorPicker는 selectedColorArgb/onColorSelected만
 * 지키면 되는 controlled component라 그대로 동작한다.
 */
@Composable
private fun TextStickerEditDialog(
    initialText: String,
    initialOutlineColorArgb: Long,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (text: String, colorArgb: Long, outlineColorArgb: Long) -> Unit
) {
    var textDraft by remember { mutableStateOf(initialText) }
    var outlineColorArgbDraft by remember { mutableStateOf(initialOutlineColorArgb) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkPrimary,
        shape = RectangleShape,
        title = {
            Text(
                text = "텍스트 스티커 편집",
                color = InkPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column {
                Text(
                    text = "문구를 다시 적어봐.",
                    color = InkSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { newValue ->
                        if (
                            newValue.length <= TEXT_STICKER_MAX_LENGTH &&
                            !newValue.contains('\n')
                        ) {
                            textDraft = newValue
                        }
                    },
                    placeholder = {
                        Text("( ˶ˆᗜˆ˵ )")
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

                Spacer(modifier = Modifier.height(16.dp))

                TextStickerColorPickerSection(
                    title = "테두리색",
                    selectedColorArgb = outlineColorArgbDraft,
                    enabled = enabled,
                    onColorSelected = { outlineColorArgb ->
                        outlineColorArgbDraft = outlineColorArgb
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = textDraft.isNotBlank(),
                onClick = {
                    onConfirm(
                        textDraft,
                        labelStickerTextColorArgbFor(outlineColorArgbDraft),
                        outlineColorArgbDraft
                    )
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
