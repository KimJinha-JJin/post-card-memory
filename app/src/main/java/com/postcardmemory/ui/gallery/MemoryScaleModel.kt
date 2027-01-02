package com.postcardmemory.ui.gallery

import com.postcardmemory.data.FUTURE_MAIL_STATE_NONE
import com.postcardmemory.data.Postcard
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

internal enum class MemoryScalePeriod { ALL, YEAR, MONTH }

/**
 * 180일차 S3-A 크림 법랑 창문 저울 모션 프로파일.
 * - [DIRECT_COIL]: 기본 구현 후보(1.7초, 300ms 접촉, 기어 지연 0ms로 받침대와 지침이 1:1 동시 하강).
 * - [LEGACY_M0]: 144일차 기준선(2.4초, 400ms 접촉) — 실기기 감각 QA 대조 비교용으로 보존.
 */
internal enum class MemoryScaleMotion(val durationMs: Long, val contactMs: Long, val dropStartMs: Long) {
    DIRECT_COIL(durationMs = 1_700L, contactMs = 300L, dropStartMs = 40L),
    LEGACY_M0(durationMs = 2_400L, contactMs = 400L, dropStartMs = 60L)
}

internal val DEFAULT_MEMORY_SCALE_MOTION = MemoryScaleMotion.DIRECT_COIL
internal val MEMORY_SCALE_DURATION_MS: Long = DEFAULT_MEMORY_SCALE_MOTION.durationMs
internal val MEMORY_SCALE_CONTACT_MS: Long = DEFAULT_MEMORY_SCALE_MOTION.contactMs

// 440×325 논리 좌표계 기준 S3-A 기계 스트로크 상수 (눈금·지침 일치의 단일 기준)
internal const val MEMORY_SCALE_MAX_TRAY_Y = 21f
internal const val MEMORY_SCALE_TOP_TICK_Y = 136f
internal const val MEMORY_SCALE_TICK_SPAN = 114f
internal const val MEMORY_SCALE_MAX_OVERSHOOT_PROGRESS = 1.045

internal data class GalleryPostcardMonth(val yearMonth: YearMonth, val postcards: List<Postcard>) {
    val count: Int get() = postcards.size
}

/** 기존 월별 집계 의미와 빈 달·1~12월 순서를 유지한다. 그래프 렌더링과는 독립이다. */
internal fun postcardMonthsForYear(
    postcards: List<Postcard>, year: Int, zoneId: ZoneId = ZoneId.systemDefault()
): List<GalleryPostcardMonth> {
    val grouped = postcards.groupBy { YearMonth.from(Instant.ofEpochMilli(it.capturedAt).atZone(zoneId)) }
    return (1..12).map { month ->
        val yearMonth = YearMonth.of(year, month)
        GalleryPostcardMonth(yearMonth, grouped[yearMonth].orEmpty())
    }
}

/** 저장 통계 없이 기존 일반 보관 목록을 읽는다. 날짜 의미는 갤러리와 같다. */
internal fun memoryScalePostcards(
    postcards: List<Postcard>,
    period: MemoryScalePeriod,
    date: LocalDate,
    zone: ZoneId = ZoneId.systemDefault()
): List<Postcard> {
    val ordinary = postcards.filter { it.futureMailState == FUTURE_MAIL_STATE_NONE }
    if (period == MemoryScalePeriod.ALL) return ordinary
    val months = postcardMonthsForYear(ordinary, date.year, zone)
    return if (period == MemoryScalePeriod.YEAR) months.flatMap { it.postcards }
        else months[date.monthValue - 1].postcards
}

private val MemoryScaleCapacityFactors = longArrayOf(1, 2, 5)

/** Int 크기의 목록 전체를 담는다. HTML의 시험 입력 상한은 앱 제한이 아니다. */
internal fun memoryScaleCapacity(count: Int): Long {
    val required = count.coerceAtLeast(0).toLong()
    if (required <= 60L) return 60L
    var magnitude = 100L
    while (true) {
        for (factor in MemoryScaleCapacityFactors) {
            val capacity = magnitude * factor
            if (required <= capacity) return capacity
        }
        magnitude *= 10
    }
}

/** S3-A 창문 좌측 눈금 숫자 서식. 작은 창문 폭에서 만·억 단위를 간결하게 표기한다. */
internal fun formatMemoryScaleTickLabel(value: Long): String = when {
    value >= 100_000_000L -> String.format(Locale.US, "%.1f억", value / 100_000_000.0).replace(".0억", "억")
    value >= 10_000L -> String.format(Locale.US, "%.1f만", value / 10_000.0).replace(".0만", "만")
    else -> String.format(Locale.KOREA, "%,d", value)
}

internal data class MemoryScaleFrame(
    val trayY: Float,
    val pointerProgress: Float,
    val pointerY: Float,
    val layers: Int,
    val falling: Boolean,
    val dropY: Float,
    val finished: Boolean
)

/** 언더댐프 2차 계통 계단 응답 (직결 코일 스프링 동역학). */
private fun directCoilStepResponse(elapsedMs: Long, wn: Double, zeta: Double): Double {
    if (elapsedMs <= 0L) return 0.0
    val seconds = elapsedMs / 1000.0
    val wd = wn * sqrt(1.0 - zeta * zeta)
    val decay = exp(-zeta * wn * seconds)
    return 1.0 - decay * (cos(wd * seconds) + (zeta / sqrt(1.0 - zeta * zeta)) * sin(wd * seconds))
}

private fun legacyMemoryScaleResponse(elapsedMs: Long, w: Double, d: Double): Double {
    if (elapsedMs <= 0L) return 0.0
    val seconds = elapsedMs / 1000.0
    return 1.0 - exp(-d * seconds) * (cos(w * seconds) + d / w * sin(w * seconds))
}

/**
 * 180일차 S3-A 직결 코일 응답: 받침대 기둥과 지침이 하나의 축으로 직결되어
 * 접촉 시각([MemoryScaleMotion.contactMs]) 이후 동일한 위상으로 압축·감쇠·안착한다.
 */
internal fun memoryScaleFrame(
    count: Int,
    elapsedMs: Long,
    reducedMotion: Boolean = false,
    motion: MemoryScaleMotion = DEFAULT_MEMORY_SCALE_MOTION
): MemoryScaleFrame {
    val safeCount = count.coerceAtLeast(0)
    val finished = reducedMotion || safeCount == 0 || elapsedMs >= motion.durationMs
    val time = elapsedMs.coerceAtLeast(0L)
    val ratio = safeCount.toDouble() / memoryScaleCapacity(safeCount)
    val loadTime = time - motion.contactMs

    val trayNorm: Double
    val pointerNorm: Double
    if (finished) {
        trayNorm = ratio
        pointerNorm = ratio
    } else if (motion == MemoryScaleMotion.DIRECT_COIL) {
        val step = directCoilStepResponse(loadTime, wn = 19.5, zeta = 0.52)
        val clamped = (ratio * step).coerceIn(0.0, MEMORY_SCALE_MAX_OVERSHOOT_PROGRESS)
        trayNorm = clamped
        pointerNorm = clamped
    } else {
        val trayStep = legacyMemoryScaleResponse(loadTime, 21.0, 20.0)
        val pointerStep = legacyMemoryScaleResponse(loadTime, 16.0, 15.0)
        trayNorm = (ratio * trayStep).coerceIn(0.0, MEMORY_SCALE_MAX_OVERSHOOT_PROGRESS)
        pointerNorm = (ratio * pointerStep).coerceIn(0.0, MEMORY_SCALE_MAX_OVERSHOOT_PROGRESS)
    }

    val falling = safeCount > 0 && !finished && time in motion.dropStartMs until motion.contactMs
    val dropDuration = (motion.contactMs - motion.dropStartMs).toDouble()
    val dropProgress = ((time - motion.dropStartMs) / dropDuration).coerceIn(0.0, 1.0)
    val dropHeight = if (motion == MemoryScaleMotion.DIRECT_COIL) -62.0 else -68.0
    val progress = pointerNorm.toFloat()

    return MemoryScaleFrame(
        trayY = (MEMORY_SCALE_MAX_TRAY_Y * trayNorm).toFloat(),
        pointerProgress = progress,
        pointerY = MEMORY_SCALE_TOP_TICK_Y + MEMORY_SCALE_TICK_SPAN * progress,
        layers = if (finished || time >= motion.contactMs) safeCount.coerceAtMost(12) else 0,
        falling = falling,
        dropY = if (finished) 0f else (dropHeight * (1.0 - dropProgress * dropProgress)).toFloat(),
        finished = finished
    )
}
