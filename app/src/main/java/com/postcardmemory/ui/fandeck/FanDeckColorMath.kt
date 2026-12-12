package com.postcardmemory.ui.fandeck

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * 자유색 창의 색 계산. 확정 목업(day160-color-fandeck)의 OKLab/OKLCH 식을 그대로 옮겼다
 * (Ottosson 계수, 선형 sRGB 클램프, 색역 최대 채도 이진 탐색 20회·상한 0.37).
 *
 * 핵심 원칙: 창이 들고 있는 "지금 색"은 늘 정확한 ARGB 하나다. 조절기 위치(계열·밝기·선명함)는
 * 그 색에서 뽑은 표시용 상태일 뿐이고, 사용자가 조절기를 직접 움직였을 때만 새 ARGB가 만들어진다.
 * 그래서 창을 열기만 하거나 그대로 적용하면 색공간 왕복의 반올림 오차가 저장값에 섞이지 않는다.
 */

/** 계열(h, 도) · 밝기(L, 0~1) · 선명함(r = 그 밝기·계열에서 낼 수 있는 최대 채도 대비 0~1). */
data class FanDeckWorkColor(val lightness: Float, val relativeChroma: Float, val hueDegrees: Float)

private fun srgbToLinear(c: Int): Double {
    val v = c / 255.0
    return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
}

private fun linearToSrgb(v: Double): Double =
    255.0 * (if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1.0 / 2.4) - 0.055)

/** ARGB → OKLab [L, a, b]. */
fun argbToOkLab(argb: Long): DoubleArray {
    val c = argb.toInt()
    val r = srgbToLinear((c ushr 16) and 0xFF)
    val g = srgbToLinear((c ushr 8) and 0xFF)
    val b = srgbToLinear(c and 0xFF)
    val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
    val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
    val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
    return doubleArrayOf(
        0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
        1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
        0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
    )
}

private fun okLabToLinear(lightness: Double, a: Double, b: Double): DoubleArray {
    val l = (lightness + 0.3963377774 * a + 0.2158037573 * b).pow(3)
    val m = (lightness - 0.1055613458 * a - 0.0638541728 * b).pow(3)
    val s = (lightness - 0.0894841775 * a - 1.2914855480 * b).pow(3)
    return doubleArrayOf(
        4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
        -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
        -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
    )
}

private fun inGamut(lin: DoubleArray) = lin.all { it >= -1e-5 && it <= 1 + 1e-5 }

private fun lchToLinear(lightness: Double, chroma: Double, hueDegrees: Double): DoubleArray {
    val h = Math.toRadians(hueDegrees)
    return okLabToLinear(lightness, chroma * cos(h), chroma * sin(h))
}

/** 이 밝기·계열에서 sRGB 안에 들어가는 최대 OKLCH 채도(이진 탐색 20회). */
fun okMaxChroma(lightness: Double, hueDegrees: Double): Double {
    var lo = 0.0
    var hi = 0.37
    repeat(20) {
        val mid = (lo + hi) / 2
        if (inGamut(lchToLinear(lightness, mid, hueDegrees))) lo = mid else hi = mid
    }
    return lo
}

/** 선형 값을 0~1로 자른 뒤 sRGB 8비트로 반올림한 불투명 ARGB. */
fun okLchToArgb(lightness: Double, chroma: Double, hueDegrees: Double): Long {
    val lin = lchToLinear(lightness, chroma, hueDegrees)
    var argb = 0xFF000000L
    for ((i, v) in lin.withIndex()) {
        val ch = linearToSrgb(v.coerceIn(0.0, 1.0)).roundToInt().coerceIn(0, 255)
        argb = argb or (ch.toLong() shl (16 - 8 * i))
    }
    return argb
}

/** 조절기 상태 → 불투명 ARGB. */
fun workColorToArgb(work: FanDeckWorkColor): Long {
    val l = work.lightness.toDouble()
    val h = work.hueDegrees.toDouble()
    return okLchToArgb(l, work.relativeChroma * okMaxChroma(l, h), h)
}

/**
 * ARGB → 조절기 상태. 무채색에 가까우면(채도 < 0.004) 계열을 계산할 수 없으니 [previousHue]를 유지한다 —
 * HEX로 회색을 넣어도 계열 조절기가 엉뚱한 곳으로 튀지 않게 하는 목업 규칙과 같다.
 */
fun argbToWorkColor(argb: Long, previousHue: Float? = null): FanDeckWorkColor {
    val (l, a, b) = argbToOkLab(argb).let { Triple(it[0], it[1], it[2]) }
    val chroma = hypot(a, b)
    val hue = (Math.toDegrees(atan2(b, a)) + 360.0) % 360.0
    val h = if (chroma < 0.004 && previousHue != null) previousHue.toDouble() else hue
    val mc = okMaxChroma(l, h)
    val r = if (mc > 1e-4) (chroma / mc).coerceIn(0.0, 1.0) else 0.0
    return FanDeckWorkColor(l.toFloat(), r.toFloat(), h.toFloat())
}

/** "#RRGGBB" (알파는 표시하지 않는다). */
fun argbToHexText(argb: Long): String = "#%06X".format(argb and 0xFFFFFFL)

/**
 * HEX 입력 해석. "#"은 있어도 없어도 되고 3자리 약식도 받는다. 형식이 틀리면 null — 그때 `적용`은 막힌다.
 * 결과는 입력 그대로의 불투명 ARGB(근사·보정 없음).
 */
fun parseFanDeckHex(text: String): Long? {
    var s = text.trim().removePrefix("#")
    if (s.length == 3 && s.all { it.isHexDigitChar() }) s = s.map { "$it$it" }.joinToString("")
    if (s.length != 6 || !s.all { it.isHexDigitChar() }) return null
    return 0xFF000000L or s.toLong(16)
}

private fun Char.isHexDigitChar() = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

/** 두 색의 OKLab 거리 × 100(목업의 ΔE). */
fun okDeltaE(a: Long, b: Long): Double {
    val p = argbToOkLab(a)
    val q = argbToOkLab(b)
    return 100.0 * kotlin.math.sqrt((p[0] - q[0]).pow(2) + (p[1] - q[1]).pow(2) + (p[2] - q[2]).pow(2))
}

/** 밝기(0~1). 견본 위 글자·표시를 밝은/어두운 쪽으로 고를 때만 쓴다. */
fun fanDeckLuminance(argb: Long): Float {
    val c = argb.toInt()
    return (0.299f * ((c ushr 16) and 0xFF) + 0.587f * ((c ushr 8) and 0xFF) + 0.114f * (c and 0xFF)) / 255f
}

internal fun Float.nearlyEquals(other: Float, eps: Float = 1e-4f) = abs(this - other) <= eps
