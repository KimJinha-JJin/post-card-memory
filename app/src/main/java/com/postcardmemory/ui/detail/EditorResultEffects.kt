package com.postcardmemory.ui.detail

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

/**
 * 삭제·미래 발송·저장·공유가 끝났을 때 한 번만 하는 일: 짧은 안내를 띄우거나 화면을 나가고, 다 쓴
 * 결과 상태를 비운다. 그리는 것은 없다. 봉인된 엽서 화면에서는 부르지 않는다.
 * (171일차 DetailScreen에서 분리)
 */
@Composable
internal fun EditorResultEffects(
    viewModel: DetailViewModel,
    deleteState: PostcardDeleteState,
    futureMailSendState: FutureMailSendState,
    backgroundUpdateState: BackgroundUpdateState,
    layoutUpdateState: LayoutUpdateState,
    confirmSaveState: ConfirmSaveState,
    shareState: ShareState,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current

    LaunchedEffect(deleteState) {
        when (val currentDeleteState = deleteState) {
            is PostcardDeleteState.Deleted -> {
                onNavigateBack()
            }

            is PostcardDeleteState.Error -> {
                Toast.makeText(
                    context,
                    currentDeleteState.message,
                    Toast.LENGTH_SHORT
                ).show()
                viewModel.acknowledgeDeleteError()
            }

            else -> Unit
        }
    }

    LaunchedEffect(futureMailSendState) {
        when (val currentFutureMailSendState = futureMailSendState) {
            is FutureMailSendState.Sent -> {
                onNavigateBack()
            }

            is FutureMailSendState.Error -> {
                Toast.makeText(
                    context,
                    currentFutureMailSendState.message,
                    Toast.LENGTH_SHORT
                ).show()
                viewModel.acknowledgeFutureMailSendError()
            }

            else -> Unit
        }
    }

    LaunchedEffect(backgroundUpdateState) {
        if (backgroundUpdateState is BackgroundUpdateState.Success) {
            viewModel.resetBackgroundUpdateState()
        }
    }

    LaunchedEffect(layoutUpdateState) {
        if (layoutUpdateState is LayoutUpdateState.Success) {
            viewModel.resetLayoutUpdateState()
        }
    }

    LaunchedEffect(confirmSaveState) {
        when (confirmSaveState) {
            is ConfirmSaveState.Saved -> {
                Toast.makeText(
                    context,
                    "꾸미기를 저장했어!",
                    Toast.LENGTH_SHORT
                ).show()
                viewModel.acknowledgeConfirmSaveResult()
            }

            is ConfirmSaveState.Failed -> {
                Toast.makeText(
                    context,
                    "꾸미기를 저장하지 못했어. 다시 시도해줘.",
                    Toast.LENGTH_SHORT
                ).show()
                viewModel.acknowledgeConfirmSaveResult()
            }

            else -> Unit
        }
    }

    LaunchedEffect(shareState) {
        val currentShareState = shareState
        if (currentShareState is ShareState.Error) {
            Toast.makeText(
                context,
                currentShareState.message,
                Toast.LENGTH_SHORT
            ).show()
            viewModel.resetShareState()
        }
    }
}
