package com.postcardmemory.ui.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.components.EditorSlider
import com.postcardmemory.ui.theme.BrutalBlack
import com.postcardmemory.ui.theme.GraphiteAccent
import com.postcardmemory.ui.theme.NeutralLight
import kotlin.math.roundToInt

/**
 * 124일차: 손을 뗄 때 저장할 값. Material3 Slider는 썸 근처를 탭해 값이 그대로면
 * onValueChange 없이 onValueChangeFinished만 부른다. 이때 지난 드래그 값을 저장하면
 * 되돌리기로 바뀐 현재 값을 옛 값이 덮어쓰므로, 이번 조작에서 값이 바뀌었을 때만
 * 드래그 값을 쓴다.
 */
internal fun resolveConfirmedPercent(
    valueChanged: Boolean,
    draggingPercent: Int,
    currentPercent: Int
): Int = if (valueChanged) draggingPercent else currentPercent

/**
 * 사진·배경·텍스트 패널이 공유하는 퍼센트 조절 슬라이더.
 *
 * 라벨과 현재값을 한 줄에 두고 그 아래 얇은 EditorSlider만 둔다. 숫자
 * 직접 입력창과 최소·최대 범위 안내 문구는 없앴다. 드래그 중에는 로컬
 * 값을 보여 주고, 손을 떼면 외부 percent(저장 결과)를 그대로 따른다.
 * onPreviewPercentChanged·onPercentConfirmed 계약은 기존 TextSizeControl과
 * 동일해 미리보기·저장·Undo 스냅샷 로직이 그대로 유지된다.
 */
@Composable
internal fun EditorPercentSlider(
    label: String,
    percent: Int,
    minPercent: Int,
    maxPercent: Int,
    enabled: Boolean,
    onPreviewPercentChanged: (Int) -> Unit,
    onPercentConfirmed: (Int) -> Unit,
    modifier: Modifier = Modifier,
    inactiveTrackColor: Color = NeutralLight,
    /** 이름 옆의 짧은 설명. 좁아지면 줄여서 한 줄을 지킨다. */
    note: String? = null,
    /** 사진첩처럼 자리가 정해진 곳에서 슬라이더 위아래 여백만 줄인다. */
    compact: Boolean = false
) {
    var isDragging by remember { mutableStateOf(false) }
    var draggingPercent by remember { mutableIntStateOf(percent) }
    val shownPercent = if (isDragging) draggingPercent else percent

    Column(
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = BrutalBlack,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = if (note == null) Modifier.weight(1f) else Modifier
            )

            if (note != null) {
                Text(
                    text = note,
                    color = GraphiteAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                )
            }

            Text(
                text = "$shownPercent%",
                color = GraphiteAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (!compact) {
            Spacer(
                modifier = Modifier.height(4.dp)
            )
        }

        EditorSlider(
            value = shownPercent.toFloat(),
            onValueChange = { newValue ->
                val snappedPercent =
                    ((newValue / 5f).roundToInt() * 5)
                        .coerceIn(minPercent, maxPercent)

                isDragging = true
                draggingPercent = snappedPercent
                onPreviewPercentChanged(snappedPercent)
            },
            onValueChangeFinished = {
                val confirmedPercent =
                    resolveConfirmedPercent(
                        valueChanged = isDragging,
                        draggingPercent = draggingPercent,
                        currentPercent = percent
                    )
                isDragging = false
                onPercentConfirmed(confirmedPercent)
            },
            valueRange =
                minPercent.toFloat()..maxPercent.toFloat(),
            steps =
                ((maxPercent - minPercent) / 5) - 1,
            enabled = enabled,
            inactiveTrackColor = inactiveTrackColor,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (compact) Modifier.height(36.dp) else Modifier)
        )
    }
}
