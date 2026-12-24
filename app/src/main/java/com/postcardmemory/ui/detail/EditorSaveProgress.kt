package com.postcardmemory.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.theme.BrutalBlack
import com.postcardmemory.ui.theme.GalleryDangerRed
import com.postcardmemory.ui.theme.InkSecondary
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/**
 * 꾸미기 칸 맨 아래의 저장 진행 표시(레이아웃·배경 저장 중, 초안 자동 저장 상태). 상태를 읽어
 * 보여 주기만 한다. "저장됨"이 잠깐 보였다 사라지는 시간만 스스로 갖는다.
 * (171일차 DetailScreen에서 분리)
 */
@Composable
internal fun ColumnScope.EditorSaveProgress(
    layoutSaving: Boolean,
    backgroundSaving: Boolean,
    draftSaveStatus: DraftSaveStatus
) {
    if (layoutSaving) {
        Spacer(
            modifier = Modifier.height(14.dp)
        )

        Row(
            verticalAlignment =
                Alignment.CenterVertically,
            horizontalArrangement =
                Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(
                color = BrutalBlack,
                strokeWidth = 3.dp,
                modifier = Modifier.size(22.dp)
            )

            Text(
                text = "레이아웃 저장 중...",
                color = BrutalBlack,
                fontWeight = FontWeight.Bold
            )
        }
    }

    if (backgroundSaving) {
        Spacer(
            modifier = Modifier.height(14.dp)
        )

        Row(
            verticalAlignment =
                Alignment.CenterVertically,
            horizontalArrangement =
                Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(
                color = BrutalBlack,
                strokeWidth = 3.dp,
                modifier = Modifier.size(22.dp)
            )

            Text(
                text = "배경 저장 중...",
                color = BrutalBlack,
                fontWeight = FontWeight.Bold
            )
        }
    }

    // "저장됨"은 잠깐 보였다 스스로 사라진다. 나머지 상태는 그대로 유지된다.
    var showSavedBriefly by remember { mutableStateOf(false) }

    LaunchedEffect(draftSaveStatus) {
        if (draftSaveStatus is DraftSaveStatus.Saved) {
            showSavedBriefly = true
            delay(1500.milliseconds)
            showSavedBriefly = false
        } else {
            showSavedBriefly = false
        }
    }

    val draftSaveStatusText = when (draftSaveStatus) {
        DraftSaveStatus.PendingChanges,
        DraftSaveStatus.Saving -> "꾸미기 저장 중…"
        DraftSaveStatus.Saved ->
            "✓ 편집 내용 임시 저장됨".takeIf { showSavedBriefly }
        DraftSaveStatus.Failed -> "꾸미기를 저장하지 못했어"
        DraftSaveStatus.Idle -> null
    }

    AnimatedVisibility(
        visible = draftSaveStatusText != null,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Column {
            Spacer(
                modifier = Modifier.height(6.dp)
            )

            Text(
                text = draftSaveStatusText.orEmpty(),
                color =
                    if (draftSaveStatus is DraftSaveStatus.Failed) {
                        GalleryDangerRed
                    } else {
                        InkSecondary
                    },
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
