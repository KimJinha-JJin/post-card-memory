package com.postcardmemory.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.components.DecorationPresetTile
import com.postcardmemory.ui.components.EditorActionDivider
import com.postcardmemory.ui.components.EditorQuietHint
import com.postcardmemory.ui.components.EditorTextAction
import com.postcardmemory.ui.components.EditorUndoRedoButtons
import com.postcardmemory.ui.components.SealPreviewContent
import com.postcardmemory.ui.detail.inkpad.MiniStampDragListener
import com.postcardmemory.ui.detail.inkpad.MiniStampInkBench
import com.postcardmemory.ui.fandeck.ColorFanDeckRow
import com.postcardmemory.ui.theme.BrutalBlack
import com.postcardmemory.ui.theme.GalleryDangerRed
import com.postcardmemory.ui.theme.GraphiteAccent
import com.postcardmemory.ui.theme.NeutralLight
import com.postcardmemory.ui.theme.SealInkWhite
import com.postcardmemory.ui.theme.sealSelectableInkColors

@Composable
internal fun SealPickerPanel(
    photoSeals: List<PostcardSealItem>,
    selectedSealId: String?,
    onSelectSeal: (String) -> Unit,
    /** 새 도장을 집어 들었거나(인주까지 묻힘) 든 채로 잉크색을 바꿨을 때. 엽서에 십자 조준이 뜬다. */
    onHoldSeal: (SealType, Long) -> Unit,
    onDeleteSeal: (String) -> Unit,
    onEditSeal: (String, SealType, Long) -> Unit,
    isSelectedSealOutOfBounds: Boolean,
    onRestoreSealPosition: () -> Unit,
    onUndoSeal: () -> Unit,
    onRedoSeal: () -> Unit,
    canUndoSeal: Boolean,
    canRedoSeal: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    isStampAiming: Boolean = false,
    isStamping: Boolean = false,
    isStampDragging: Boolean = false,
    stampDragListener: MiniStampDragListener? = null,
    onStampSeal: () -> Unit = {},
    onCancelStampAim: () -> Unit = {}
) {
    val selectedSeal =
        photoSeals.find { it.id == selectedSealId }

    val canAddSeal = photoSeals.size < MAX_SEAL_COUNT

    // 163일차: 팝업 대신 이 패널에 작업대를 바로 펼친다. 고른 도장·잉크는 이 패널의 초안일 뿐이고,
    // 엽서에 찍거나 `저장`을 눌러야 엽서에 반영된다.
    var newTypeDraft by remember { mutableStateOf<SealType?>(null) }
    var newColorDraft by remember {
        mutableStateOf(sealSelectableInkColors.first().toArgb().toLong() and 0xFFFFFFFFL)
    }

    // `편집`을 누른 도장. 다른 도장을 고르거나 선택이 풀리면 저장하지 않고 편집을 끝낸다.
    var editingSealId by remember { mutableStateOf<String?>(null) }
    var editTypeDraft by remember { mutableStateOf(SealType.entries.first()) }
    var editColorDraft by remember { mutableStateOf(0L) }
    val editingSeal = selectedSeal?.takeIf { it.id == editingSealId && !isStampAiming }
    val isEditing = editingSeal != null

    LaunchedEffect(selectedSealId) {
        if (editingSealId != selectedSealId) editingSealId = null
    }
    BackHandler(enabled = isEditing) { editingSealId = null }

    // 미니 도장은 인주를 묻힌 뒤, 큰 소인은 고르자마자 손에 든 것으로 본다 → 엽서에 바로 십자가 뜬다.
    var benchReadyType by remember { mutableStateOf<SealType?>(null) }
    var heldType by remember { mutableStateOf<SealType?>(null) }
    // 찍으러 나간 도장이 작업대에 돌아올 때까지 true. 그동안은 같은 도장을 다시 든 것으로 보지 않는다.
    var stampOut by remember { mutableStateOf(false) }
    val readyType =
        newTypeDraft?.takeIf {
            (!it.isMiniStamp || benchReadyType == it) && !isEditing && canAddSeal && enabled && !isStamping && !stampOut
        }
    LaunchedEffect(readyType, newColorDraft) {
        if (readyType != null) {
            heldType = readyType
            onHoldSeal(readyType, newColorDraft)
        }
    }

    // 찍었거나 뒤로가기 등으로 조준이 끝나면 도장을 작업대에 돌려놓는다(한 번 묻힌 인주로 한 번 찍는다).
    var restCount by remember { mutableIntStateOf(0) }
    val wasHeld = remember { booleanArrayOf(false) }
    LaunchedEffect(isStampAiming, isStamping) {
        if (isStamping) stampOut = true
        val held = isStampAiming || isStamping
        if (wasHeld[0] && !held && newTypeDraft == heldType) {
            newTypeDraft = null
            if (stampOut) restCount++
        }
        wasHeld[0] = held
    }
    LaunchedEffect(isStamping, benchReadyType) {
        if (!isStamping && benchReadyType == null) stampOut = false
    }
    fun putDown() {
        newTypeDraft = null
        onCancelStampAim()
    }

    Column(
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy((-4).dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 작업대가 길어 스크롤해도 무엇을 누를지 바로 보이게, 할 일은 맨 윗줄 왼쪽에 모은다.
            Box(modifier = Modifier.weight(1f)) {
                SealPanelActions(
                    isEditing = isEditing,
                    isHolding = isStampAiming,
                    isInking = newTypeDraft != null && !isStampAiming && canAddSeal,
                    hasSelectedSeal = selectedSeal != null,
                    canAddSeal = canAddSeal,
                    enabled = enabled,
                    onStamp = onStampSeal,
                    onPutDown = ::putDown,
                    onStartEdit = {
                        selectedSeal?.let {
                            newTypeDraft = null
                            editTypeDraft = it.type
                            editColorDraft = it.colorArgb
                            editingSealId = it.id
                        }
                    },
                    onDelete = { selectedSeal?.let { onDeleteSeal(it.id) } },
                    onCancelEdit = { editingSealId = null },
                    onSaveEdit = {
                        editingSeal?.let { onEditSeal(it.id, editTypeDraft, editColorDraft) }
                        editingSealId = null
                    },
                    onRestorePosition =
                        if (isSelectedSealOutOfBounds) {
                            {
                                onRestoreSealPosition()
                                editingSealId = null
                            }
                        } else {
                            null
                        }
                )
            }

            EditorUndoRedoButtons(
                canUndo = canUndoSeal,
                canRedo = canRedoSeal,
                onUndo = onUndoSeal,
                onRedo = onRedoSeal,
                enabled = enabled && !isStampDragging && !isEditing,
                undoContentDescription = "실행 취소",
                redoContentDescription = "다시 실행"
            )

            Text(
                text = "${photoSeals.size} / ${MAX_SEAL_COUNT}개",
                color = GraphiteAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        SealWorkbench(
            selectedType = if (isEditing) editTypeDraft else newTypeDraft,
            colorArgb = if (isEditing) editColorDraft else newColorDraft,
            showKey = editingSeal?.id to restCount,
            enabled = enabled,
            onTypeSelected = {
                when {
                    isEditing -> editTypeDraft = it
                    // 든 도장을 다시 누르면 내려놓고, 다른 도장을 누르면 바꿔 든다.
                    newTypeDraft == it -> putDown()
                    else -> {
                        newTypeDraft = it
                        onCancelStampAim()
                    }
                }
            },
            onColorSelected = { if (isEditing) editColorDraft = it else newColorDraft = it },
            onReadyChange = { benchReadyType = it },
            isStampAway = isStampDragging || isStamping || stampOut,
            dragListener = stampDragListener.takeIf { isStampAiming && !isEditing }
        )

        // 이미 찍은 도장 목록. 엽서의 도장을 직접 눌러 고를 수도 있다.
        if (photoSeals.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "찍은 도장",
                color = BrutalBlack,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                photoSeals.forEach { seal ->
                    DecorationPresetTile(
                        onClick = {
                            putDown()
                            onSelectSeal(seal.id)
                        },
                        enabled = enabled,
                        previewModifier = Modifier.size(56.dp),
                        backgroundColor = sealTileBackground(seal.colorArgb),
                        selected = seal.id == selectedSealId
                    ) {
                        SealPreviewContent(
                            type = seal.type,
                            color = Color(seal.colorArgb),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

/**
 * 도장은 채움 없는 얇은 선으로만 그려져서 흰 잉크는 밝은 배경에서 선 자체가 안 보인다.
 * 흰 잉크일 때만 대비 배경을 남겨 저장된 도장과 고르는 중인 도장을 볼 수 있게 한다.
 */
private fun sealTileBackground(colorArgb: Long): Color {
    val isWhiteInk = colorArgb == (SealInkWhite.toArgb().toLong() and 0xFFFFFFFFL)
    return if (isWhiteInk) NeutralLight else Color.Transparent
}

/** 도장 패널 맨 윗줄의 할 일. 도장을 들면 `도장 찍기 | 내려놓기`, 찍은 도장은 `편집 | 삭제`, 편집 중에는 `취소 | 저장`. */
@Composable
private fun SealPanelActions(
    isEditing: Boolean,
    isHolding: Boolean,
    isInking: Boolean,
    hasSelectedSeal: Boolean,
    canAddSeal: Boolean,
    enabled: Boolean,
    onStamp: () -> Unit,
    onPutDown: () -> Unit,
    onStartEdit: () -> Unit,
    onDelete: () -> Unit,
    onCancelEdit: () -> Unit,
    onSaveEdit: () -> Unit,
    /** 도장이 엽서 밖으로 나갔을 때만 준다. 초안이 아니라 바로 적용되는 교정이다. */
    onRestorePosition: (() -> Unit)?
) {
    if (!isEditing && !isHolding && (isInking || !hasSelectedSeal)) {
        EditorQuietHint(
            text =
                when {
                    isInking -> "인주를 묻히고 있어."
                    canAddSeal -> "찍을 도장을 눌러 골라봐."
                    else -> "도장은 최대 ${MAX_SEAL_COUNT}개까지 찍을 수 있어."
                }
        )
        return
    }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isEditing) {
            EditorTextAction(text = "취소", onClick = onCancelEdit, enabled = enabled)
            EditorActionDivider()
            EditorTextAction(text = "저장", onClick = onSaveEdit, enabled = enabled)
            if (onRestorePosition != null) {
                EditorActionDivider()
                EditorTextAction(text = "위치 되돌리기", onClick = onRestorePosition, enabled = enabled)
            }
        } else if (isHolding) {
            EditorTextAction(text = "도장 찍기", onClick = onStamp, enabled = enabled)
            EditorActionDivider()
            EditorTextAction(text = "내려놓기", onClick = onPutDown, enabled = enabled)
        } else {
            if (hasSelectedSeal) {
                EditorTextAction(text = "편집", onClick = onStartEdit, enabled = enabled)
                EditorActionDivider()
                EditorTextAction(
                    text = "삭제",
                    onClick = onDelete,
                    enabled = enabled,
                    contentColor = GalleryDangerRed
                )
            }
        }
    }
}

/**
 * 새 도장 고르기와 `편집`이 함께 쓰는 작업대. 미니 도장 4종은 도장 몸체를 직접 눌러 고르고(고르면 인주에
 * 한 번 눌린다), 큰 소인 4종은 전용 몸체가 정해질 때까지 선택 줄에서 고른다. 고른 값은 호출부의 초안이다.
 *
 * 처음 펼칠 때와 [showKey]가 바뀔 때(편집 시작·끝)는 눌리는 움직임·진동 없이 바로 준비 상태로 보여 준다.
 */
@Composable
private fun SealWorkbench(
    selectedType: SealType?,
    colorArgb: Long,
    showKey: Any?,
    enabled: Boolean,
    onTypeSelected: (SealType) -> Unit,
    onColorSelected: (Long) -> Unit,
    onReadyChange: (SealType?) -> Unit,
    isStampAway: Boolean,
    dragListener: MiniStampDragListener?
) {
    MiniStampInkBench(
        selectedType = selectedType,
        inkArgb = colorArgb,
        startReady = true,
        showKey = showKey,
        enabled = enabled,
        onStampClick = onTypeSelected,
        onReadyChange = onReadyChange,
        isStampAway = isStampAway,
        dragListener = dragListener
    )

    Spacer(modifier = Modifier.height(6.dp))

    // 도장 8종과 잉크색이 스크롤 없이 한눈에 보이게 큰 소인과 잉크색을 한 줄에 둔다.
    // 견본집은 아이콘에서 오른쪽 위로 펼쳐지므로 잉크색이 왼쪽이다. 고른 색은 초안에만 담긴다.
    Row(verticalAlignment = Alignment.Top) {
        ColorFanDeckRow(
            title = "잉크 색상",
            colorArgb = colorArgb,
            enabled = enabled,
            onColorSelected = onColorSelected,
            previewThroughSelection = true,
            compact = true
        )

        Spacer(modifier = Modifier.width(10.dp))

        SealTypeTileRow(
            types = SealType.entries.filterNot { it.isMiniStamp },
            selectedType = selectedType,
            colorArgb = colorArgb,
            enabled = enabled,
            onTypeSelected = onTypeSelected
        )
    }
}

@Composable
private fun SealTypeTileRow(
    types: List<SealType>,
    selectedType: SealType?,
    colorArgb: Long,
    enabled: Boolean,
    onTypeSelected: (SealType) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        types.forEach { type ->
            DecorationPresetTile(
                onClick = { onTypeSelected(type) },
                enabled = enabled,
                previewModifier = Modifier.size(44.dp),
                backgroundColor = sealTileBackground(colorArgb),
                label = type.label,
                selected = type == selectedType
            ) {
                SealPreviewContent(
                    type = type,
                    color = Color(colorArgb),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
