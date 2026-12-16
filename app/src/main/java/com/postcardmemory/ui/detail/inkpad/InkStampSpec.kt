package com.postcardmemory.ui.detail.inkpad

import androidx.annotation.DrawableRes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import com.postcardmemory.R
import com.postcardmemory.ui.components.sealImageRes
import com.postcardmemory.ui.detail.SealType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * 작업대 도장 8종과 인주통의 모양 정보(mm). 이미지는 162일차 미니 도장과 같은 카메라·빛·10px/mm로 뽑았고
 * (docs/ai/mockups/day164-large-stamp/export-app-assets.html), 여기 값은 그림자·가림·찍는 크기 계산에만 쓴다.
 */

/** 도장을 이루는 덩어리 하나. 윤곽 점은 (x, z)이고 위로 갈수록 [upper]로 좁아진다. */
class StampPart(val lower: List<Offset>, val y0: Float, val y1: Float, val upper: List<Offset> = lower)

/** 다른 도장의 그림자를 받는 반듯한 앞면. */
class StampFront(val halfX: Float, val y0: Float, val y1: Float, val z: Float)

class InkStampSpec(
    @DrawableRes val bodyRes: Int,
    val imageWidth: Int,
    val imageHeight: Int,
    /** 이미지 안에서 발바닥 중심이 있는 픽셀. */
    val imageFoot: Offset,
    val parts: List<StampPart>,
    /** 바닥 반폭. 엽서에 찍을 때 이 폭이 문양 폭이 된다. */
    val baseHalfMm: Float,
    /** 인주에 닿는 바닥 윤곽과, 인주에 남는 눌린 자국 윤곽. */
    val base: List<Offset>,
    val dent: List<Offset>,
    /** 떨어질 때 실이 생기는 자리(앞 가장자리 x, 오른쪽 가장자리 z). */
    val strandX: List<Float>,
    val strandZ: List<Float>,
    /** 윗면 라벨의 문양 칸(높이, 중심 z, 반폭). */
    val labelY: Float,
    val labelZ: Float,
    val labelHalfMm: Float,
    /** 그림자를 받는 윗면(높이와 윤곽). 손잡이가 가리는 도장은 두지 않는다. */
    val top: Pair<Float, List<Offset>>?,
    val front: StampFront?,
    /** 작업대에서 옮기기 전에 곧게 들어 올리는 높이. */
    val liftMm: Float = TRAVEL_LIFT_MM,
    /** 엽서 위에서 기준점 아래로 내려오는 몸체 길이(내려 둔 만큼 + 앞 모서리 + 틈). */
    val heldBelowMm: Float = HELD_BODY_BELOW_MM
)

/** 작업대에 그릴 도장 한 개(모양 + 몸체 이미지 + 라벨 문양). */
class InkStampArt(val spec: InkStampSpec, val body: ImageBitmap, val pattern: ImageBitmap)

class InkPadSpec(
    /** 이미지 안에서 바닥 중심이 있는 픽셀. */
    val imageFoot: Offset,
    val halfMm: Float,
    val inkHalfMm: Float,
    /** 단(반폭, 윗면 높이): 깔린 뚜껑 → 몸체 → 인주. */
    val tiers: List<Pair<Float, Float>>,
    /** 맨 먼저 그린다. 겹치는 도장이 없는 배치에서, 구워 둔 바닥 그림자가 옆 도장 몸체에 얹히지 않게 한다. */
    val drawFirst: Boolean
) {
    companion object {
        /** 162일차 P1 인주통(디버그 조작감 실험실). */
        val P1 = InkPadSpec(InkpadGeo.p1Foot, InkpadGeo.PAD_HALF_MM, InkpadGeo.INK_HALF_MM, InkpadGeo.PAD_TIERS, drawFirst = false)

        /** 164일차 확정: P1과 같은 생김새·높이로, 큰 소인 바닥까지 닿게 넓힌 공용 인주통. */
        val WIDE =
            InkPadSpec(Offset(330f, 240f), 21.5f, 16f, listOf(21.5f to 4.4f, 20.2f to 12.4f, 17f to InkpadGeo.INK_TOP_MM), drawFirst = true)
    }
}

class InkPadArt(val spec: InkPadSpec, val body: ImageBitmap, val inkLayer: ImageBitmap)

internal fun rectOutline(halfX: Float, halfZ: Float = halfX, centerZ: Float = 0f): List<Offset> =
    listOf(Offset(-halfX, centerZ - halfZ), Offset(halfX, centerZ - halfZ), Offset(halfX, centerZ + halfZ), Offset(-halfX, centerZ + halfZ))

private fun ring(count: Int, radius: Float, phase: Float = 0f): List<Offset> =
    List(count) { i -> ((i + phase) * 2.0 * PI / count).let { a -> Offset(radius * cos(a).toFloat(), radius * sin(a).toFloat()) } }

private fun disc(radius: Float) = ring(28, radius)

/** [half]는 중심에서 변까지의 거리. */
private fun octagon(half: Float) = ring(8, half / cos(PI / 8).toFloat(), 0.5f)

val MINI_STAMP_SPEC =
    InkStampSpec(
        bodyRes = R.drawable.inkpad_bench_mini_stamp_body,
        imageWidth = 344,
        imageHeight = 371,
        imageFoot = InkpadGeo.fFoot,
        parts = listOf(StampPart(rectOutline(InkpadGeo.F_HALF_MM - 0.4f), 0f, InkpadGeo.F_HEIGHT_MM)),
        baseHalfMm = InkpadGeo.F_HALF_MM,
        base = rectOutline(InkpadGeo.F_HALF_MM),
        dent = rectOutline(InkpadGeo.F_RUBBER_HALF_MM - 0.3f),
        strandX = listOf(-7f, 0.5f, 7.5f),
        strandZ = listOf(5f, -4f),
        labelY = InkpadGeo.F_HEIGHT_MM,
        labelZ = 0f,
        labelHalfMm = InkpadGeo.F_LABEL_INNER_HALF_MM,
        top = InkpadGeo.F_HEIGHT_MM to rectOutline(InkpadGeo.F_HALF_MM - 0.5f),
        front = StampFront(InkpadGeo.F_HALF_MM - 0.5f, 0.3f, InkpadGeo.F_HEIGHT_MM - 0.8f, InkpadGeo.F_HALF_MM)
    )

private const val LARGE_HALF_MM = 16f
private const val LARGE_DENT_HALF_MM = 14.9f

private fun largeStamp(
    @DrawableRes bodyRes: Int,
    imageWidth: Int,
    imageHeight: Int,
    imageFoot: Offset,
    outline: (Float) -> List<Offset>,
    parts: List<StampPart>,
    labelY: Float,
    labelHalfMm: Float,
    labelZ: Float = 0f,
    top: List<Offset>? = null,
    front: StampFront? = null,
    liftMm: Float = TRAVEL_LIFT_MM
) = InkStampSpec(
    bodyRes = bodyRes,
    imageWidth = imageWidth,
    imageHeight = imageHeight,
    imageFoot = imageFoot,
    parts = parts,
    baseHalfMm = LARGE_HALF_MM,
    base = outline(LARGE_HALF_MM),
    dent = outline(LARGE_DENT_HALF_MM),
    strandX = listOf(-9f, 0.5f, 9.5f),
    strandZ = listOf(6f, -5f),
    labelY = labelY,
    labelZ = labelZ,
    labelHalfMm = labelHalfMm,
    top = top?.let { labelY to it },
    front = front,
    liftMm = liftMm,
    heldBelowMm = HELD_COVER_MM + 10.5f
)

/** 원형 소인: 호두나무 원판과 금속 고리, 버섯 손잡이. */
private val POSTMARK_SPEC =
    largeStamp(
        R.drawable.inkpad_bench_postmark_body, 326, 366, Offset(163f, 294f),
        outline = { disc(it) },
        parts = listOf(StampPart(disc(16f), 0f, 10.5f), StampPart(disc(9.2f), 10.5f, 15f), StampPart(disc(13.2f), 15f, 26.5f)),
        labelY = 26.5f,
        labelHalfMm = 10.2f,
        top = disc(12.6f)
    )

/** 물결 취소선: 체리나무 판과 뒤쪽 가로 손잡이. */
private val WAVE_SPEC =
    largeStamp(
        R.drawable.inkpad_bench_wave_body, 440, 398, Offset(220f, 301f),
        outline = { rectOutline(it) },
        parts = listOf(StampPart(rectOutline(16f), 0f, 14.5f), StampPart(rectOutline(16.6f, 5f, -10.2f), 14.5f, 24.6f)),
        labelY = 14.5f,
        labelHalfMm = 8.7f,
        labelZ = 5.6f,
        front = StampFront(15.5f, 0.3f, 13.7f, 16f)
    )

/** AIR MAIL: 너도밤나무 밑단과 넓은 남색 윗단. 글자를 테두리 안으로 줄인 문양은 라벨에만 쓴다. */
private val AIR_MAIL_SPEC =
    largeStamp(
        R.drawable.inkpad_bench_airmail_body, 460, 394, Offset(230f, 297f),
        outline = { rectOutline(it) },
        parts = listOf(StampPart(rectOutline(16f), 0f, 11.5f), StampPart(rectOutline(19.5f, 12.6f), 13f, 23f)),
        labelY = 23f,
        labelHalfMm = 9.8f,
        top = rectOutline(19f, 12.1f),
        front = StampFront(19f, 13.5f, 22.2f, 12.6f)
    )

/** 별 도장: 금속 띠를 두른 팔각 뿔대. 인주통 바로 옆에서 떠나므로 조금 더 들어 올린다. */
private val STAR_SPEC =
    largeStamp(
        R.drawable.inkpad_bench_star_body, 346, 348, Offset(173f, 272f),
        outline = { octagon(it) },
        parts = listOf(StampPart(octagon(16f), 0f, 10f), StampPart(octagon(15.6f), 10f, 24f, octagon(12.4f))),
        labelY = 24f,
        labelHalfMm = 9.9f,
        top = octagon(11.9f),
        liftMm = 14f
    )

internal val SealType.inkStampSpec: InkStampSpec
    get() =
        when (this) {
            SealType.CIRCLE_POSTMARK -> POSTMARK_SPEC
            SealType.WAVE_CANCEL -> WAVE_SPEC
            SealType.AIR_MAIL -> AIR_MAIL_SPEC
            SealType.STAR -> STAR_SPEC
            SealType.DOG_PAW, SealType.PIGEON_TRACK, SealType.HEART, SealType.STAR_STAMP -> MINI_STAMP_SPEC
        }

/** 몸체 윗면 라벨에 칠할 문양. 미니 도장은 엽서에 찍히는 이미지 그대로, 큰 소인은 라벨 전용 이미지다. */
internal val SealType.inkStampLabelRes: Int
    get() =
        when (this) {
            SealType.CIRCLE_POSTMARK -> R.drawable.inkpad_bench_postmark_label
            SealType.WAVE_CANCEL -> R.drawable.inkpad_bench_wave_label
            SealType.AIR_MAIL -> R.drawable.inkpad_bench_airmail_label
            SealType.STAR -> R.drawable.inkpad_bench_star_label
            SealType.DOG_PAW, SealType.PIGEON_TRACK, SealType.HEART, SealType.STAR_STAMP -> sealImageRes(this)!!
        }
