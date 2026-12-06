package com.postcardmemory.ui.detail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.R

/** D2 상단 기능줄. 선택 원천과 이동 콜백은 호출부 Pager가 소유한다. */
@Composable
internal fun EditorTopTabBar(
    selectedPage: Int,
    labels: List<String>,
    enabled: Boolean,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // 두 자원을 줄에서 읽어 모든 칸/안단에 공유한다. 선택마다 decode하지 않는다.
    val surface = ImageBitmap.imageResource(R.drawable.editor_canvas_surface)
    val foldLight = ImageBitmap.imageResource(R.drawable.editor_canvas_fold_light)
    val reducedMotion = rememberEditorToolbarReducedMotion()
    val labelHeight = with(LocalDensity.current) { maxOf(44.dp, 11.sp.toDp() * 1.3f + 30.dp) }
    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(labelHeight + 11.dp).selectableGroup()
        ) {
            labels.forEachIndexed { pageIndex, pageLabel ->
                val pageSelected = selectedPage == pageIndex
                val drop by animateFloatAsState(
                    targetValue = editorCanvasDropDp(pageSelected),
                    animationSpec = if (reducedMotion) snap() else tween(EDITOR_CANVAS_MOTION_MS),
                    label = "editorCanvasDrop$pageIndex"
                )
                // 터치 칸은 고정. 시각 라벨만 이동한다. 가용폭336dp 미만은 별도 UX 검토 대상.
                Box(
                    modifier = Modifier.weight(1f).fillMaxSize()
                        .selectable(selected = pageSelected, enabled = enabled, role = Role.Tab) {
                            onTabSelected(pageIndex)
                        }
                        .semantics { contentDescription = "$pageLabel 편집" }
                        .padding(top = 7.dp, start = .5.dp, end = .5.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(labelHeight)
                            .graphicsLayer { translationY = (if (reducedMotion) editorCanvasDropDp(pageSelected) else drop).dp.toPx() }
                            .editorCanvasLabel(surface, foldLight, pageIndex, pageSelected),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Text(
                            text = pageLabel,
                            color = Color(editorCanvasInkArgb(pageSelected)),
                            fontSize = 11.sp,
                            fontWeight = if (pageSelected) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 10.dp).clearAndSetSemantics { }
                        )
                    }
                }
            }
        }
        // 공통 안단이 라벨 위를 덮어 두 끝이 함께 끼워진 구조를 만든다.
        Box(Modifier.fillMaxWidth().height(12.dp).editorCanvasHem(surface, labels.size))
    }
}

/** 하단의 세부 종류 선택은 기존 종이 라벨/빠끔이 문법 그대로 유지한다. */
@Composable
internal fun EditorSubcategoryNavBar(
    options: List<String>,
    selectedIndex: Int,
    onOptionSelected: (Int) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    PaperLabelSubcategoryNavRow(
        options = options,
        selectedIndex = selectedIndex,
        onOptionSelected = onOptionSelected,
        enabled = enabled,
        modifier = modifier
    )
}
