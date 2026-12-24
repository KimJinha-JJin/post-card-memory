package com.postcardmemory.ui.detail

import androidx.compose.runtime.Composable
import com.postcardmemory.ui.theme.BrutalBlack
import com.postcardmemory.ui.theme.GalleryDangerRed

/**
 * 내보내기·배경·레이아웃 저장 결과를 알리는 창 네 가지. 상태마다 정해진 창 하나를 띄우고, 확인하면
 * 그 상태만 되돌린다. 창 모양은 [SaveResultAlertDialog]가 맡는다. (171일차 DetailScreen에서 분리)
 */
@Composable
internal fun EditorSaveResultDialogs(
    exportState: ExportState,
    backgroundUpdateState: BackgroundUpdateState,
    layoutUpdateState: LayoutUpdateState,
    onResetExport: () -> Unit,
    onResetBackground: () -> Unit,
    onResetLayout: () -> Unit
) {
    if (exportState is ExportState.Success) {
        SaveResultAlertDialog(
            title = "저장 완료!",
            titleColor = BrutalBlack,
            body = "1:1 포스트카드 이미지를 휴대폰 갤러리에 저장했어.\n\nPictures/PostcardMemory 앨범에서 확인할 수 있어.",
            onAcknowledge = onResetExport,
            // 상단 내보내기 버튼 연타가 창을 닫고 새 내보내기로 이어지지 않게 한다.
            dismissOnClickOutside = false
        )
    }

    (exportState as? ExportState.Error)?.let {
            exportError ->

        SaveResultAlertDialog(
            title = "저장하지 못했어",
            titleColor = GalleryDangerRed,
            body = exportError.message,
            onAcknowledge = onResetExport
        )
    }

    (
            backgroundUpdateState
                    as? BackgroundUpdateState.Error
            )?.let { backgroundError ->

            SaveResultAlertDialog(
                title = "배경을 저장하지 못했어",
                titleColor = GalleryDangerRed,
                body = backgroundError.message,
                onAcknowledge = onResetBackground
            )
        }

    (
            layoutUpdateState
                    as? LayoutUpdateState.Error
            )?.let { layoutError ->

            SaveResultAlertDialog(
                title = "레이아웃을 저장하지 못했어",
                titleColor = GalleryDangerRed,
                body = layoutError.message,
                onAcknowledge = onResetLayout
            )
        }
}
