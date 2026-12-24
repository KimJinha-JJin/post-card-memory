package com.postcardmemory.ui.detail

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.postcardmemory.ui.theme.BrutalBlack
import com.postcardmemory.ui.theme.InkPrimary
import com.postcardmemory.ui.theme.PaperSurface

/**
 * 저장/내보내기 결과 안내 다이얼로그(현재 DetailScreen 호출부 4곳)의 공통 UI. 어떤 상태가 언제 표시될지,
 * 어떤 reset 함수를 호출할지는 호출부(DetailScreen)의 책임이며 이 Composable은
 * 그 판단을 하지 않는다.
 *
 * [dismissOnClickOutside]는 125일차에 더했다. 파일 내보내기가 상단바 버튼 한 번으로
 * 실행되면서, 연타하면 완료 창이 바깥 탭에 닫히고 다음 탭이 새 내보내기가 됐다. 그래서
 * 내보내기 완료 창만 false로 넘겨 확인 버튼(또는 뒤로가기)으로만 닫히게 한다.
 *
 * 147일차 D: 바탕을 Material 기본값 대신 다른 꾸미기 창과 같은 종이색(PaperSurface)으로,
 * 모서리를 4dp로 지정했다. 본문 글자도 종이 위 기본 잉크(InkPrimary)로 맞췄다.
 * 148일차: 꾸미기 대화창 직각 정비에 맞춰 모서리를 0dp(직각)로 바꿨다.
 */
@Composable
internal fun SaveResultAlertDialog(
    title: String,
    titleColor: Color,
    body: String,
    onAcknowledge: () -> Unit,
    dismissOnClickOutside: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onAcknowledge,
        properties = DialogProperties(dismissOnClickOutside = dismissOnClickOutside),
        containerColor = PaperSurface,
        textContentColor = InkPrimary,
        shape = RoundedCornerShape(SAVE_RESULT_DIALOG_CORNER_DP.dp),
        title = {
            Text(
                text = title,
                color = titleColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Text(text = body)
        },
        confirmButton = {
            TextButton(onClick = onAcknowledge) {
                Text(
                    text = "확인",
                    color = BrutalBlack,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

/** 저장 결과 창 모서리(dp). 147일차 D 4dp → 148일차 꾸미기 대화창과 같은 직각(0). */
internal const val SAVE_RESULT_DIALOG_CORNER_DP = 0
