package com.postcardmemory.ui.detail

import android.content.Intent
import android.widget.Toast
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.launch

/**
 * 준비된 엽서 이미지를 미리 보여 주고 다른 앱으로 보낸다. 창 모양은 [SharePreviewBottomSheet]가,
 * 이미지 준비와 상태는 ViewModel이 맡고 여기서는 보내기 실행만 한다. 창이 닫히거나 보내기가 끝나면
 * [onFinished]로 알린다. (171일차 DetailScreen에서 분리)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostcardShareSheet(
    file: File,
    onFinished: () -> Unit
) {
    val context = LocalContext.current

    val shareSheetState = rememberModalBottomSheetState()
    val shareScope = rememberCoroutineScope()
    var isLaunchingShareChooser by remember { mutableStateOf(false) }

    fun dismissShareSheet() {
        shareScope.launch {
            shareSheetState.hide()
            onFinished()
        }
    }

    fun launchShareChooser() {
        if (isLaunchingShareChooser) return

        if (!file.exists() || file.length() == 0L) {
            Toast.makeText(
                context,
                "공유 이미지를 준비하지 못했어",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        isLaunchingShareChooser = true

        val shareUri =
            runCatching {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }.getOrNull()

        if (shareUri == null) {
            Toast.makeText(
                context,
                "엽서를 공유할 수 없어",
                Toast.LENGTH_SHORT
            ).show()
            isLaunchingShareChooser = false
            return
        }

        val shareIntent =
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

        runCatching {
            context.startActivity(
                Intent.createChooser(shareIntent, "엽서 공유하기")
            )
        }.onFailure {
            Toast.makeText(
                context,
                "이 이미지를 받을 수 있는 앱이 없어",
                Toast.LENGTH_SHORT
            ).show()
        }

        isLaunchingShareChooser = false
        dismissShareSheet()
    }

    SharePreviewBottomSheet(
        file = file,
        enabled = !isLaunchingShareChooser,
        sheetState = shareSheetState,
        onDismissed = onFinished,
        onShare = { launchShareChooser() }
    )
}
