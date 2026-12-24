package com.postcardmemory.ui.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.postcardmemory.utils.DoodleTool

/**
 * 편집 화면 맨 아래에 붙어 있는 작업대. 테이프 탭과 낙서 탭에서만 도구가 놓이고, 다른 탭에서는 종이
 * 바닥만 남는다. 어떤 도구를 집었는지는 DetailScreen이 갖고, 여기서는 고른 결과만 알린다.
 * (171일차 DetailScreen에서 분리)
 */
@Composable
internal fun BoxScope.EditorBottomDock(
    paperTile: ImageBitmap,
    currentPage: Int,
    enabled: Boolean,
    tapeWorkspace: TapeWorkspaceInteraction,
    tapePlaceSession: MaskingTapePlaceSession,
    doodleTool: DoodleTool?,
    doodleColorArgb: Long,
    onDoodleToolChange: (DoodleTool?) -> Unit,
    onHeightChanged: (Int) -> Unit
) {
    // 102일차: 하단 편집 메뉴 바닥에도 엽서 바깥과 같은 종이를 깐다. 무늬 기준점을 화면
    // 종이와 맞춰(이 영역의 위치만큼 옮김) 경계에서 섬유가 끊겨 보이지 않게 한다.
    var editorDockOffsetInRoot by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .onGloballyPositioned {
                editorDockOffsetInRoot = it.positionInParent()
                onHeightChanged(it.size.height)
            }
            .editorPaperBackground(paperTile) { editorDockOffsetInRoot }
            .navigationBarsPadding()
            .padding(top = 4.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (currentPage == MASKING_TAPE_TAB_PAGE_INDEX) {
                TapeWorkspaceDock(tapeWorkspace,enabled && !tapePlaceSession.isAiming && !tapePlaceSession.isPlacing)
            } else if (currentPage == DOODLE_TAB_PAGE_INDEX) {
                DoodleStationeryTray(
                    selectedTool = doodleTool,
                    inkColorArgb = doodleColorArgb,
                    onToolTapped = { tool ->
                        onDoodleToolChange(nextDoodleToolSelection(doodleTool, tool))
                    },
                    enabled = enabled
                )
            }
        }
    }
}

/** 편집 화면의 알림 두 자리: 일반 알림은 상단 기능바 아래, 스티커 통 알림은 하단 작업대 위. */
@Composable
internal fun BoxScope.EditorSnackbars(
    hostState: SnackbarHostState,
    stashHostState: SnackbarHostState,
    topHeightPx: Int,
    dockHeightPx: Int
) {
    // 행동바와 기능줄을 가리지 않도록 실측한 상단 전체 영역 아래에 띄운다.
    // 알림창 색(종이 배경·잉크 글자·금갈색 버튼)은 테마의 inverse 색이 정한다.
    SnackbarHost(
        hostState = hostState,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = with(LocalDensity.current) { topHeightPx.toDp() })
    )

    SnackbarHost(
        hostState = stashHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = with(LocalDensity.current) { dockHeightPx.toDp() })
    )
}
