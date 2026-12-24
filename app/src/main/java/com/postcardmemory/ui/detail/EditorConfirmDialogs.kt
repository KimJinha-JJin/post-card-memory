package com.postcardmemory.ui.detail

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.theme.GalleryDangerRed
import com.postcardmemory.ui.theme.InkPrimary
import com.postcardmemory.ui.theme.InkSecondary
import com.postcardmemory.ui.theme.PaperSurface

/**
 * 편집 화면의 되돌리기 어려운 행동을 한 번 더 묻는 창. 언제 띄울지와 확인 뒤 무엇을 할지는
 * DetailScreen이 정하고, 여기서는 문구와 모양만 맡는다. (171일차 DetailScreen에서 분리)
 */
@Composable
internal fun DeletePostcardDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        // 148일차: Material 기본(28dp·기본 바탕) 대신 다른 꾸미기 창과 같은 종이색·직각.
        // 위험 강조는 아래 "삭제" 버튼의 GalleryDangerRed가 그대로 맡는다.
        containerColor = PaperSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkPrimary,
        shape = RectangleShape,
        title = {
            Text(
                text = "이 엽서를 삭제할까?",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Text(
                text =
                    "삭제하면 되돌릴 수 없어."
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm
            ) {
                Text(
                    text = "삭제",
                    color = GalleryDangerRed,
                    fontWeight =
                        FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss
            ) {
                Text("취소", color = InkSecondary, fontWeight = FontWeight.Medium)
            }
        }
    )
}

/** 손그림 무늬를 보관함에서 빼기 전 확인. 엽서에 이미 깐 무늬는 그대로 남는다. */
@Composable
internal fun RemoveStashedPatternDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkPrimary,
        shape = RectangleShape,
        title = { Text(text = "이 무늬를 보관함에서 뺄까?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = { Text(text = "엽서에 이미 깐 무늬는 그대로 남아.") },
        confirmButton = {
            TextButton(
                onClick = onConfirm
            ) {
                Text(text = "빼기", color = GalleryDangerRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("취소", color = InkSecondary, fontWeight = FontWeight.Medium)
            }
        }
    )
}
