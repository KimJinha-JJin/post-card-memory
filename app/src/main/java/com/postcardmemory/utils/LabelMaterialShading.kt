package com.postcardmemory.utils

import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 149일차 C4 "압착·표면 물성 혼합형" 라벨 재질 값. 사용자가 고른 HTML 목업
 * (docs/ai/mockups/day149-label-embossing-study.html의 C4)의 값을 그대로 옮겼다.
 * 실물 측정값이 아니라 승인된 시각 기준값이므로 임의로 약하게 바꾸지 않는다.
 *
 * 길이는 전부 em(= 글자 크기 px) 비율이라 화면과 2048px 저장 이미지에서 같은
 * 모양이 나온다.
 */
internal object LabelMaterialC4 {
    /** 돌출 높이(em). */
    const val HEIGHT_EM = 0.098
    /** 경사면 폭 σ(em) — 글자 마스크를 이만큼 흐려 높이 지도를 만든다. */
    const val SIGMA_EM = 0.045
    /** 글자 가장자리 번짐(em). 백화·접촉 명암의 글자 안/밖 가중치에 쓴다. */
    const val EDGE_EM = 0.008
    const val LIT = 0.55
    const val DARK = 0.62
    /** 글자 바깥 테이프 면의 접촉 그늘 / 빛 가중치. */
    const val OUTSIDE = 0.76
    const val OUTSIDE_LIT = 0.17
    /** 응력 백화: 꼭대기 / 경사면 가산. */
    const val CORE = 0.79
    const val EDGE_BOOST = 0.24
    /** 밝은 테이프(어두운 글자) 경사면의 옅은 백화 기운. */
    const val HAZE = 0.14
    /** 백화 불균일(굵은 격자 한 겹). */
    const val WHITEN_VAR = 0.12
    const val WHITEN_CELL_EM = 0.062
    /** 표면 요철. */
    const val GRAIN = 0.050
    const val GRAIN_COARSE_EM = 0.062
    const val GRAIN_FINE_EM = 0.026
    const val GRAIN_FINE_WEIGHT = 0.35
    /** 솟은 글자 위 요철은 기존 강도의 40%. */
    const val GRAIN_ON_LETTER = 0.4
    /** 획 위 반사광 세기와 광택 지수. */
    const val SPEC = 0.28
    const val SHININESS = 24.0

    /** 결정적 질감 시드. 잔 요철은 +7, 백화 얼룩은 +21. */
    const val SEED = 149
    const val FINE_SEED_OFFSET = 7
    const val WHITEN_SEED_OFFSET = 21

    /** 빛 방향(좌상단 위쪽). 라벨과 함께 회전한다 — 라벨 좌표계에 고정. */
    const val LIGHT_X_RAW = -0.55
    const val LIGHT_Y_RAW = -0.55
    const val LIGHT_Z_RAW = 0.63
}

/**
 * 라벨 글자 재질을 픽셀 배열 위에서 계산하는 순수 Kotlin 엔진. Android 클래스에
 * 의존하지 않아 JVM 테스트에서 HTML 목업 계산과 숫자 단위로 대조할 수 있다.
 *
 * 계산 순서는 목업 drawPhysicalText와 같다:
 * 글자 마스크 → 가우시안 근사 블러(높이 지도) → 중앙차분 기울기·법선 →
 * 응력 백화 → 경사면 명암 → 반사광 → 표면 요철.
 */
internal object LabelMaterialShading {

    private val light: DoubleArray = run {
        val n = sqrt(
            LabelMaterialC4.LIGHT_X_RAW * LabelMaterialC4.LIGHT_X_RAW +
                LabelMaterialC4.LIGHT_Y_RAW * LabelMaterialC4.LIGHT_Y_RAW +
                LabelMaterialC4.LIGHT_Z_RAW * LabelMaterialC4.LIGHT_Z_RAW
        )
        doubleArrayOf(
            LabelMaterialC4.LIGHT_X_RAW / n,
            LabelMaterialC4.LIGHT_Y_RAW / n,
            LabelMaterialC4.LIGHT_Z_RAW / n
        )
    }

    /** Blinn 반사용 half 벡터(빛 + 시선(0,0,1)). */
    private val half: DoubleArray = run {
        val hx = light[0]
        val hy = light[1]
        val hz = light[2] + 1.0
        val n = sqrt(hx * hx + hy * hy + hz * hz)
        doubleArrayOf(hx / n, hy / n, hz / n)
    }

    // ── 결정적 노이즈 ─────────────────────────────────────────────

    /**
     * 목업 hash2와 같은 결과. JS Math.imul = Kotlin Int 곱셈(32비트 wrap),
     * JS `>>>` = Kotlin `ushr`, `(h >>> 0)` = unsigned 32비트 값.
     */
    fun hash2(x: Int, y: Int, s: Int): Double {
        var h = (x * 374761393) xor (y * 668265263) xor (s * 982451653)
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h.toLong() and 0xFFFFFFFFL).toDouble() / 4294967295.0
    }

    /** 목업 vnoise: smoothstep 보간 값 노이즈. */
    fun valueNoise(u: Double, v: Double, s: Int): Double {
        val fx0 = floor(u)
        val fy0 = floor(v)
        val x0 = toInt32(fx0)
        val y0 = toInt32(fy0)
        val fx = u - fx0
        val fy = v - fy0
        val sx = fx * fx * (3 - 2 * fx)
        val sy = fy * fy * (3 - 2 * fy)
        val a = hash2(x0, y0, s)
        val b = hash2(x0 + 1, y0, s)
        val c = hash2(x0, y0 + 1, s)
        val d = hash2(x0 + 1, y0 + 1, s)
        val top = a + (b - a) * sx
        return top + ((c + (d - c) * sx) - top) * sy
    }

    /** 목업 grain(xEm, yEm, c1, c2, fineW). 좌표는 em이라 해상도와 무관하게 같은 무늬. */
    fun grain(xEm: Double, yEm: Double): Double =
        (valueNoise(xEm / LabelMaterialC4.GRAIN_COARSE_EM, yEm / LabelMaterialC4.GRAIN_COARSE_EM, LabelMaterialC4.SEED) - 0.5) * 1.3 +
            (valueNoise(
                xEm / LabelMaterialC4.GRAIN_FINE_EM,
                yEm / LabelMaterialC4.GRAIN_FINE_EM,
                LabelMaterialC4.SEED + LabelMaterialC4.FINE_SEED_OFFSET
            ) - 0.5) * LabelMaterialC4.GRAIN_FINE_WEIGHT

    /** 백화 불균일(굵은 격자 하나) — 목업 whitenCoarse 분기. */
    fun whitenVariation(xEm: Double, yEm: Double): Double =
        (valueNoise(
            xEm / LabelMaterialC4.WHITEN_CELL_EM,
            yEm / LabelMaterialC4.WHITEN_CELL_EM,
            LabelMaterialC4.SEED + LabelMaterialC4.WHITEN_SEED_OFFSET
        ) - 0.5) * 2 * LabelMaterialC4.WHITEN_VAR

    /** JS ToInt32(정수 double → 32비트 wrap). 실사용 좌표에서는 범위를 넘지 않는다. */
    private fun toInt32(v: Double): Int = v.toLong().toInt()

    // ── 가우시안 근사 블러(상자 블러 3회) ──────────────────────────

    /** 목업 boxesForGauss와 같은 상자 크기 목록. */
    fun boxesForGauss(sigma: Double, n: Int): IntArray {
        val wIdeal = sqrt(12 * sigma * sigma / n + 1)
        var wl = floor(wIdeal).toInt()
        if (wl % 2 == 0) wl--
        val wu = wl + 2
        val m = jsRound((12 * sigma * sigma - n * wl * wl - 4 * n * wl - 3 * n) / (-4 * wl - 4).toDouble())
        return IntArray(n) { i -> if (i < m) wl else wu }
    }

    /** JS Math.round(0.5는 +∞ 방향). */
    private fun jsRound(v: Double): Int = floor(v + 0.5).toInt()

    private fun boxH(s: FloatArray, d: FloatArray, w: Int, h: Int, r: Int) {
        val k = 1.0 / (2 * r + 1)
        for (y in 0 until h) {
            val o = y * w
            var acc = 0.0
            var x = 0
            while (x <= r && x < w) { acc += s[o + x]; x++ }
            for (xx in 0 until w) {
                d[o + xx] = (acc * k).toFloat()
                val xa = xx + r + 1
                val xr = xx - r
                if (xa < w) acc += s[o + xa]
                if (xr >= 0) acc -= s[o + xr]
            }
        }
    }

    private fun boxV(s: FloatArray, d: FloatArray, w: Int, h: Int, r: Int) {
        val k = 1.0 / (2 * r + 1)
        for (x in 0 until w) {
            var acc = 0.0
            var y = 0
            while (y <= r && y < h) { acc += s[y * w + x]; y++ }
            for (yy in 0 until h) {
                d[yy * w + x] = (acc * k).toFloat()
                val ya = yy + r + 1
                val yr = yy - r
                if (ya < h) acc += s[ya * w + x]
                if (yr >= 0) acc -= s[yr * w + x]
            }
        }
    }

    /** 목업 blur: σ<0.35px면 원본 복사, 아니면 상자 블러 3회(가로→세로). */
    fun blur(src: FloatArray, w: Int, h: Int, sigma: Double, checkpoint: () -> Unit = {}): FloatArray {
        require(src.size == w * h) { "배열 크기 불일치" }
        if (sigma < 0.35) return src.copyOf()
        val a = src.copyOf()
        val b = FloatArray(a.size)
        for (size in boxesForGauss(sigma, 3)) {
            val r = (size - 1) / 2
            if (r <= 0) continue
            boxH(a, b, w, h, r)
            checkpoint()
            boxV(b, a, w, h, r)
            checkpoint()
        }
        return a
    }

    // ── 재질 계산 ─────────────────────────────────────────────────

    /**
     * [pixels](테이프 면이 이미 그려진 비-premultiplied ARGB)에 글자 재질을 입힌다.
     *
     * @param mask 글자 마스크(0~1, 글자를 흰색으로 그린 알파/255). 크기 w×h.
     * @param pxPerEm 글자 크기(px). em 단위 값을 px로 바꾸는 배율.
     * @param textArgb 문자색. 밝으면(lum>0.5) 테이프가 하얗게 변하는 백화 경로,
     *   어두우면(밝은 테이프) 어두운 글자 + 경사면의 옅은 백화 기운 경로.
     * @param checkpoint 행마다 호출. 취소 확인 지점(예외를 던지면 계산이 즉시 멈춘다).
     */
    fun shade(
        pixels: IntArray,
        mask: FloatArray,
        w: Int,
        h: Int,
        pxPerEm: Double,
        textArgb: Int,
        checkpoint: () -> Unit = {}
    ) {
        require(w > 0 && h > 0) { "크기는 양수여야 함" }
        require(pixels.size == w * h && mask.size == w * h) { "배열 크기 불일치" }
        require(pxPerEm > 0.0 && pxPerEm.isFinite()) { "글자 크기는 양수여야 함" }

        val px = pxPerEm
        val hs = blur(mask, w, h, LabelMaterialC4.SIGMA_EM * px, checkpoint)
        val mb = if (LabelMaterialC4.EDGE_EM > 0) blur(mask, w, h, LabelMaterialC4.EDGE_EM * px, checkpoint) else mask

        val tr = (textArgb ushr 16) and 0xFF
        val tg = (textArgb ushr 8) and 0xFF
        val tb = textArgb and 0xFF
        val lightText = (0.299 * tr + 0.587 * tg + 0.114 * tb) / 255.0 > 0.5
        val k = LabelMaterialC4.HEIGHT_EM * px * 0.5
        val slopeRef = LabelMaterialC4.HEIGHT_EM / (2.5 * LabelMaterialC4.SIGMA_EM)
        val lx = light[0]; val ly = light[1]; val lz = light[2]
        val hx = half[0]; val hy = half[1]; val hz = half[2]
        val specFlat = hz.pow(LabelMaterialC4.SHININESS)

        for (y in 0 until h) {
            checkpoint()
            for (x in 0 until w) {
                val i = y * w + x
                val argb = pixels[i]
                val alpha = argb ushr 24
                if (alpha == 0) continue

                val hl = if (x > 0) hs[i - 1].toDouble() else 0.0
                val hr = if (x < w - 1) hs[i + 1].toDouble() else 0.0
                val hu = if (y > 0) hs[i - w].toDouble() else 0.0
                val hd = if (y < h - 1) hs[i + w].toDouble() else 0.0
                val gx = (hr - hl) * k
                val gy = (hd - hu) * k
                val inv = 1 / sqrt(1 + gx * gx + gy * gy)
                val nx = -gx * inv
                val ny = -gy * inv
                val nz = inv
                val m = mb[i].toDouble()
                val sm = min(1.0, hypot(gx, gy) / slopeRef)
                val xEm = x / px
                val yEm = y / px
                val gn = grain(xEm, yEm)

                var r = ((argb ushr 16) and 0xFF).toDouble()
                var g = ((argb ushr 8) and 0xFF).toDouble()
                var b = (argb and 0xFF).toDouble()

                if (!lightText) {
                    // 밝은 테이프: 글자색은 현행 어두운 문자색, 경사면에만 옅은 백화 기운
                    r += (tr - r) * m; g += (tg - g) * m; b += (tb - b) * m
                    val hz2 = sm * LabelMaterialC4.HAZE * (0.3 + 0.7 * m)
                    r += (255 - r) * hz2; g += (255 - g) * hz2; b += (255 - b) * hz2
                } else {
                    // 어두운·유채 테이프: 테이프 자체가 하얗게 변함(글자 안에서만)
                    val wv = whitenVariation(xEm, yEm)
                    val wt = clamp01(m * (LabelMaterialC4.CORE + sm * LabelMaterialC4.EDGE_BOOST + wv))
                    r += (tr - r) * wt; g += (tg - g) * wt; b += (tb - b) * wt
                }

                // 경사면 명암 — 글자 안과 바로 바깥 테이프 면이 같은 표면으로 이어진다
                val dd = (nx * lx + ny * ly + nz * lz) - lz
                val wgt = m + (1 - m) * LabelMaterialC4.OUTSIDE
                val wgtLit = m + (1 - m) * LabelMaterialC4.OUTSIDE_LIT
                if (dd > 0) {
                    val t = clamp01(dd * LabelMaterialC4.LIT * wgtLit)
                    r += (255 - r) * t; g += (255 - g) * t; b += (255 - b) * t
                } else {
                    val t = clamp01(-dd * LabelMaterialC4.DARK * wgt)
                    r -= r * t; g -= g * t; b -= b * t
                }

                // 획 위 반사광(Blinn). 평평한 면의 기본값은 빼서 경사면에서만 반짝인다
                val nh = max(0.0, nx * hx + ny * hy + nz * hz)
                val s = max(0.0, nh.pow(LabelMaterialC4.SHININESS) - specFlat) * LabelMaterialC4.SPEC * (0.4 + 0.6 * m)
                r += (255 - r) * s; g += (255 - g) * s; b += (255 - b) * s

                // 표면 요철. 솟은 글자 위에서는 40%로 감쇠
                val gk = 1 - m * (1 - LabelMaterialC4.GRAIN_ON_LETTER)
                val f = 1 + gn * LabelMaterialC4.GRAIN * gk
                r *= f; g *= f; b *= f

                pixels[i] = (alpha shl 24) or (toByteClamped(r) shl 16) or (toByteClamped(g) shl 8) or toByteClamped(b)
            }
        }
    }

    private fun clamp01(v: Double): Double = if (v < 0) 0.0 else if (v > 1) 1.0 else v

    /** 캔버스 Uint8ClampedArray 저장 규칙: 0~255로 자르고 .5는 짝수 쪽으로 반올림. */
    internal fun toByteClamped(v: Double): Int {
        if (v.isNaN()) return 0
        if (v <= 0.0) return 0
        if (v >= 255.0) return 255
        return Math.rint(v).roundToInt()
    }
}
