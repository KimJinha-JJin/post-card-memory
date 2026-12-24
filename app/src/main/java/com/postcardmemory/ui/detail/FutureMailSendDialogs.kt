package com.postcardmemory.ui.detail

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.futuremail.isSelectableFutureMailDate
import com.postcardmemory.ui.futuremail.localStartOfDayToMaterialDatePickerUtcMillis
import com.postcardmemory.ui.futuremail.materialDatePickerUtcMillisToLocalStartOfDay
import com.postcardmemory.ui.futuremail.startOfDayMillis
import com.postcardmemory.ui.theme.InkDisabled
import com.postcardmemory.ui.theme.InkPrimary
import com.postcardmemory.ui.theme.InkSecondary
import com.postcardmemory.ui.theme.PaperDivider
import com.postcardmemory.ui.theme.PaperSurface
import com.postcardmemory.ui.theme.SunsetGold
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 미래 우체통으로 보내는 두 단계 창(날짜 고르기 → 마지막 확인). 고른 날짜와 창이 열렸는지는
 * DetailScreen이 갖고, 달력 상태는 창이 떠 있는 동안에만 산다. (171일차 DetailScreen에서 분리)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FutureMailDatePickerDialog(
    onDateChosen: (deliverAtMillis: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val nowMillis = remember { System.currentTimeMillis() }

    val tomorrowLocalStartOfDay = remember(nowMillis) {
        startOfDayMillis(nowMillis + 24L * 60 * 60 * 1000)
    }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis =
            localStartOfDayToMaterialDatePickerUtcMillis(tomorrowLocalStartOfDay),
        selectableDates = remember {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    isSelectableFutureMailDate(
                        selectedDateMillis =
                            materialDatePickerUtcMillisToLocalStartOfDay(utcTimeMillis),
                        nowMillis = nowMillis
                    )
            }
        }
    )

    // 171일차: 바탕을 지정하지 않으면 Material 기본 연보라가 나온다. 달력 구조는 그대로 두고 종이색만 맞춘다.
    val datePickerColors = DatePickerDefaults.colors(
        containerColor = PaperSurface,
        dividerColor = PaperDivider
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        shape = RectangleShape,
        colors = datePickerColors,
        confirmButton = {
            TextButton(
                onClick = {
                    val selectedUtcMillis = datePickerState.selectedDateMillis
                    if (selectedUtcMillis != null) {
                        onDateChosen(
                            materialDatePickerUtcMillisToLocalStartOfDay(selectedUtcMillis)
                        )
                    }
                },
                enabled = datePickerState.selectedDateMillis != null
            ) {
                Text(
                    text = "다음",
                    color = if (datePickerState.selectedDateMillis != null) SunsetGold else InkDisabled,
                    fontWeight = FontWeight.Bold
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
    ) {
        DatePicker(
            state = datePickerState,
            colors = datePickerColors,
            title = {
                Text(
                    text = "이 엽서를 언제 다시 만나고 싶어?",
                    modifier = Modifier.padding(
                        start = 24.dp,
                        end = 12.dp,
                        top = 16.dp
                    )
                )
            },
            headline = {
                Text(
                    text = "한 번 보낸 엽서는 도착하는 날까지\n다시 열어볼 수 없어.",
                    color = InkSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(
                        start = 24.dp,
                        end = 12.dp,
                        bottom = 8.dp
                    )
                )
            }
        )
    }
}

/** 보내면 그날까지 열 수 없음을 알리는 마지막 확인. */
@Composable
internal fun FutureMailConfirmDialog(
    deliverAt: Long,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val formattedDate = remember(deliverAt) {
        DateTimeFormatter
            .ofPattern("yyyy년 M월 d일", Locale.KOREA)
            .format(Instant.ofEpochMilli(deliverAt).atZone(ZoneId.systemDefault()))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        // 148일차: 종이색 바탕·잉크 글자·직각(Material 기본 28dp 대신).
        containerColor = PaperSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkPrimary,
        shape = RectangleShape,
        title = {
            Text(
                text = "정말 보낼까?",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Text(
                text = "${formattedDate}까지\n이 엽서를 다시 열어볼 수 없어."
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm
            ) {
                Text(
                    text = "엽서 보내기",
                    color = SunsetGold,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss
            ) {
                Text("아직 안 보낼래", color = InkSecondary, fontWeight = FontWeight.Medium)
            }
        }
    )
}
