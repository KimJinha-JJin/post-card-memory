package com.postcardmemory.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.detail.LabelTapePalette
import com.postcardmemory.ui.detail.LabelTapeStyle
import com.postcardmemory.ui.detail.labelTapePalette
import com.postcardmemory.utils.LabelStickerRenderer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * 라벨 스티커 기본(scale=1.0) 글자 크기. 라벨 폭·두께가 전부 여기서
 * 파생되므로, 최대 문구 길이(LABEL_STICKER_MAX_LENGTH)와 짝을 이뤄
 * 가장 긴 한글 문구도 미리보기 엽서 안에 들어오도록 정해진 값이다.
 */
val LABEL_STICKER_BASE_FONT_SIZE_SP = 15f

/**
 * 라벨 재질 비트맵이 달라지는 입력 전부. 위치·회전·들림·선택 상태는 여기에
 * 없으므로 그것들이 바뀌어도 재질을 다시 계산하지 않는다(빛이 라벨 좌표계에
 * 고정이라 회전해도 비트맵 내용이 같다). 서체·자간은 고정 규칙이라
 * [fontSizePx](화면 density·글꼴 배율 포함)만으로 글자 측정 조건이 정해진다.
 * 재질 설정·시드는 코드 상수라 앱 버전 안에서 바뀌지 않는다.
 */
internal data class LabelMaterialKey(
    val text: String,
    val palette: LabelTapePalette,
    val fontSizePx: Float
)

/**
 * 라벨 한 개의 "가장 최근 입력에 맞는 재질 비트맵" 보관소. 컴포저블이 살아 있는
 * 동안만 존재하고(전역 캐시 없음), 다른 라벨과 공유하지 않는다.
 *
 * - 같은 키로 다시 요청하면 계산하지 않는다(위치·회전 변경 등).
 * - 계산은 [dispatcher](기본 Dispatchers.Default)에서 하고, 렌더러의 행 단위
 *   checkpoint가 취소를 확인해 이전 입력의 계산을 실제로 멈춘다.
 * - 계산이 끝났더라도 그 사이 취소됐으면(더 새 입력이 들어옴·화면 이탈)
 *   withContext가 결과를 버리므로 늦게 도착한 옛 결과가 화면에 덮어쓰지 않는다.
 * - 새 비트맵이 준비될 때까지 이전 비트맵은 그대로 둔다. 이전 비트맵은 화면
 *   그리기 스레드가 아직 참조할 수 있어 recycle하지 않고 GC에 맡긴다.
 */
internal class LatestLabelMaterial<K, B>(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default
) {
    class Shown<K, B>(val key: K, val value: B)

    var shown: Shown<K, B>? by mutableStateOf(null)
        private set

    suspend fun refresh(key: K, render: (key: K, checkpoint: () -> Unit) -> B) {
        if (shown?.key == key) return
        val value = withContext(dispatcher) {
            val context = coroutineContext
            render(key) { context.ensureActive() }
        }
        shown = Shown(key, value)
    }
}

/**
 * 라벨프린터에서 뽑은 플라스틱 테이프 한 조각의 미리보기. 실제 그리기는
 * 저장 이미지와 완전히 같은 [LabelStickerRenderer]에 맡기고, 여기서는
 * 그 렌더러가 알려준 크기에 컴포저블 레이아웃을 맞추는 일만 한다 —
 * 이 컴포저블의 레이아웃 크기가 곧 보이는 라벨 크기라서 제스처 히트
 * 영역·중앙 정렬 계산이 여백 없이 그대로 맞아떨어진다.
 *
 * 149일차 C4: 재질은 픽셀 계산이라 [LatestLabelMaterial]이 백그라운드에서
 * 비트맵을 만들고, 화면은 그 비트맵만 붙인다.
 */
@Composable
fun LabelStickerContent(
    text: String,
    style: LabelTapeStyle,
    fontSizeSp: Float,
    modifier: Modifier = Modifier,
    customTapeColorArgb: Long? = null
) {
    val density = LocalDensity.current
    val fontSizePx = with(density) { fontSizeSp.sp.toPx() }

    // 저장 이미지 쪽(PostcardImageExporter)도 같은 labelTapePalette를 부른다 —
    // 테이프색·문자색 결정 로직이 화면 전용/export 전용으로 갈라지지 않는다.
    val palette = remember(style, customTapeColorArgb) {
        labelTapePalette(
            style = style,
            customTapeColorArgb = customTapeColorArgb
        )
    }

    val textPaint = remember(fontSizePx) {
        LabelStickerRenderer.createTextPaint(fontSizePx)
    }

    val labelWidthPx = remember(text, fontSizePx, textPaint) {
        LabelStickerRenderer.labelWidthPx(
            text = text,
            fontSizePx = fontSizePx,
            textPaint = textPaint
        )
    }
    val labelHeightPx = LabelStickerRenderer.labelHeightPx(fontSizePx)

    val labelWidthDp = with(density) { labelWidthPx.toDp() }
    val labelHeightDp = with(density) { labelHeightPx.toDp() }

    val materialKey = LabelMaterialKey(text, palette, fontSizePx)
    val material = remember { LatestLabelMaterial<LabelMaterialKey, ImageBitmap>() }
    LaunchedEffect(materialKey) {
        material.refresh(materialKey) { key, checkpoint ->
            // 비트맵 생성용 Paint는 계산 스레드 전용으로 새로 만든다(화면 Paint와 공유하지 않음).
            LabelStickerRenderer.renderBitmap(
                text = key.text,
                palette = key.palette,
                fontSizePx = key.fontSizePx,
                checkpoint = checkpoint
            )?.asImageBitmap() ?: ImageBitmap(1, 1)
        }
    }

    Canvas(
        modifier = modifier.size(labelWidthDp, labelHeightDp)
    ) {
        val shown = material.shown
        when {
            shown != null && shown.key == materialKey ->
                drawImage(shown.value, topLeft = Offset.Zero)

            // 문구·색만 바뀌어 새 비트맵을 계산하는 동안: 같은 크기 조건의 이전
            // 비트맵을 가운데 맞춰 잠깐 유지한다(글자가 가운데 정렬이라 덜 튄다).
            shown != null && shown.key.fontSizePx == materialKey.fontSizePx ->
                drawImage(
                    shown.value,
                    topLeft = Offset(
                        ((size.width - shown.value.width) / 2f),
                        0f
                    )
                )

            // 처음 붙는 라벨: 같은 직각 테이프 면 + 평평한 글자로 잠깐 표시한다.
            // 로딩 표시·애니메이션은 두지 않는다. 최종 표현은 실기기 QA에서 정한다.
            else -> drawIntoCanvas { canvas ->
                LabelStickerRenderer.drawProvisional(
                    canvas = canvas.nativeCanvas,
                    text = text,
                    palette = palette,
                    fontSizePx = fontSizePx,
                    left = 0f,
                    top = 0f,
                    textPaint = textPaint
                )
            }
        }
    }
}
