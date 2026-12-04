package com.postcardmemory.utils

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import java.nio.ByteBuffer
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * 152일차 연필·색연필 종이 결 텍스처(목업 C안 "종이 결 반응형"의 Android 근사).
 *
 * 목업(docs/ai/mockups/day152-pencil-research/pencil.js)은 픽셀마다 종이 결을
 * 계산하지만, 앱에서는 그 결과 모양을 이음매 없는 [TILE_SIZE]×[TILE_SIZE] A8 타일로
 * 한 번만 구워 BitmapShader로 칠한다. 타일 한 칸 = 엽서 논리 좌표(2048 기준) 1단위라,
 * 캔버스를 LOGICAL_SIZE 기준으로 맞춘 drawDoodleStrokes 안에서는 미리보기·내보내기
 * 해상도와 관계없이 같은 위치·같은 크기의 결이 나온다.
 *
 * - 이미지 파일이 아니라 순수 계산으로 결정적으로 만든다(같은 입력 → 같은 바이트).
 * - 연필은 잔결, 색연필은 큰 결 + 발색 얼룩에 반응해 서로 다른 흔적을 남긴다.
 * - 목업과 달리 가장자리 끊김을 따로 계산하지 않고(타일의 빈 곳이 대신함),
 *   색연필 발색 얼룩은 색 밝기가 아니라 농도로만 흔든다(흰색이 회색으로 더러워지지 않음).
 *
 * 값은 초기 구현값이며 실기기 QA 뒤 조정할 수 있다.
 */
internal object DoodleGrainTexture {

    const val TILE_SIZE = 512

    /** 목업 C안 기본 질감 강도. */
    const val TEXTURE_STRENGTH = 0.85f

    /** 1차(엽서 고정 결) 패스와 2차(획 시드로 민 결) 패스가 기본 농도에서 나눠 갖는 비율. */
    const val PRIMARY_PASS_SHARE = 0.82f
    const val SECONDARY_PASS_SHARE = 0.30f

    enum class Kind(
        /** 획 기본 농도(목업 base). */
        val baseDensity: Float,
        /** 잔결 비중(나머지는 큰 결). */
        val fineWeight: Float,
        /** 이 높이보다 낮은 종이 골은 비어 있다(× 질감 강도). */
        val threshold: Float,
        val softness: Float,
        /** 솟은 곳일수록 더 진하게 묻는 정도. */
        val peakGain: Float,
        /** 발색 얼룩(농도 흔들림) 세기. 0이면 없음. */
        val pigmentJitter: Float
    ) {
        PENCIL(baseDensity = 0.90f, fineWeight = 0.78f, threshold = 0.40f, softness = 0.07f, peakGain = 0.30f, pigmentJitter = 0f),
        COLORED_PENCIL(baseDensity = 0.74f, fineWeight = 0.32f, threshold = 0.50f, softness = 0.16f, peakGain = 0.18f, pigmentJitter = 0.30f)
    }

    fun kindFor(tool: DoodleTool): Kind? = when (tool) {
        DoodleTool.PENCIL -> Kind.PENCIL
        DoodleTool.COLORED_PENCIL -> Kind.COLORED_PENCIL
        else -> null
    }

    /**
     * 타일 알파(0~255)를 행 우선으로 만든다. 순수 계산이라 JVM 테스트에서 그대로 검증한다.
     * 모든 노이즈 격자 주기가 [TILE_SIZE]를 나누어떨어지게 잡아 상하좌우가 이어진다.
     */
    fun generateAlpha(kind: Kind, strength: Float = TEXTURE_STRENGTH): ByteArray {
        val n = TILE_SIZE
        val out = ByteArray(n * n)
        val threshold = kind.threshold * strength
        val jitter = kind.pigmentJitter * strength
        for (y in 0 until n) {
            for (x in 0 until n) {
                // 잔결: 약 3.2·1.77 단위 칸. 큰 결: 가로로 긴 종이 섬유 + 축 정렬 두 번째 층.
                val f = stretch(
                    0.62f * tileNoise(x, y, 160, 160, 0f, 0f, 1) +
                        0.38f * tileNoise(x, y, 290, 290, 17.3f, 5.1f, 2),
                    2.1f
                )
                val q = stretch(
                    0.6f * tileNoise(x, y, 36, 94, 0f, 0f, 3) +
                        0.4f * tileNoise(x, y, 67, 25, 3.7f, 9.2f, 4),
                    2.2f
                )
                val g = kind.fineWeight * f + (1f - kind.fineWeight) * q
                var a = smoothStep(threshold - kind.softness, threshold + kind.softness, g) *
                    (1f - kind.peakGain + kind.peakGain * g)
                if (jitter > 0f) {
                    val blotch = 0.5f * q + 0.5f * tileNoise(x, y, 28, 28, 11.1f, 4.4f, 5)
                    a *= 1f + jitter * (blotch - 0.5f) * 2f * 0.8f
                }
                out[y * n + x] = (a.coerceIn(0f, 1f) * 255f).roundToInt().toByte()
            }
        }
        return out
    }

    private val tiles = HashMap<Kind, Bitmap>()

    /** 종류별 타일 비트맵. 처음 한 번만 만들고 이후에는 재사용한다(불변, 스레드 안전). */
    fun tile(kind: Kind): Bitmap = synchronized(tiles) {
        tiles.getOrPut(kind) {
            Bitmap.createBitmap(TILE_SIZE, TILE_SIZE, Bitmap.Config.ALPHA_8).apply {
                copyPixelsFromBuffer(ByteBuffer.wrap(generateAlpha(kind)))
                setHasMipMap(true)
                prepareToDraw()
            }
        }
    }

    /** 테스트·진단용: 만들어 둔 타일 수. */
    internal val cachedTileCount: Int get() = synchronized(tiles) { tiles.size }

    /**
     * 그릴 때마다 새 Shader를 만든다(비트맵은 공유). Shader의 위치 행렬은 그리는 쪽마다
     * 달라 미리보기와 내보내기 스레드가 한 객체를 함께 고치지 않게 하기 위해서다.
     */
    fun shader(kind: Kind, offsetX: Float = 0f, offsetY: Float = 0f): BitmapShader =
        BitmapShader(tile(kind), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            if (offsetX != 0f || offsetY != 0f) {
                setLocalMatrix(Matrix().apply { setTranslate(offsetX, offsetY) })
            }
        }

    /** 획 id에서 뽑는 2차 패스 결 오프셋(논리 단위, 0..TILE_SIZE). 순서·다른 획과 무관하다. */
    fun secondaryOffset(strokeId: String): Pair<Float, Float> {
        var h = 0x811C9DC5.toInt()
        for (ch in strokeId) {
            h = h xor ch.code
            h *= 16777619
        }
        val u = h.toLong() and 0xFFFFFFFFL
        val ox = (u and 0x1FF).toFloat() + 0.37f
        val oy = ((u ushr 9) and 0x1FF).toFloat() + 0.61f
        return ox to oy
    }

    private fun stretch(v: Float, gain: Float): Float = ((v - 0.5f) * gain + 0.5f).coerceIn(0f, 1f)

    private fun smoothStep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /**
     * 주기 경계에서 이어지는 값 노이즈. 픽셀 좌표 x를 periodX칸으로 나눠 격자를 만들고,
     * 격자 번호를 주기로 감아 타일 가장자리에서 반대편과 같은 값을 쓴다.
     */
    private fun tileNoise(x: Int, y: Int, periodX: Int, periodY: Int, shiftX: Float, shiftY: Float, layer: Int): Float {
        val u = (x + 0.5f) * periodX / TILE_SIZE + shiftX
        val v = (y + 0.5f) * periodY / TILE_SIZE + shiftY
        val xi = floor(u).toInt()
        val yi = floor(v).toInt()
        val xf = u - xi
        val yf = v - yi
        val sx = xf * xf * (3f - 2f * xf)
        val sy = yf * yf * (3f - 2f * yf)
        val x0 = Math.floorMod(xi, periodX)
        val x1 = Math.floorMod(xi + 1, periodX)
        val y0 = Math.floorMod(yi, periodY)
        val y1 = Math.floorMod(yi + 1, periodY)
        val salt = layer * 1013
        val a = hash(x0 + salt, y0 - salt)
        val b = hash(x1 + salt, y0 - salt)
        val c = hash(x0 + salt, y1 - salt)
        val d = hash(x1 + salt, y1 - salt)
        return a + (b - a) * sx + (c - a) * sy + (a - b - c + d) * sx * sy
    }

    private fun hash(x: Int, y: Int): Float {
        var h = x * 374761393 + y * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h.toLong() and 0xFFFFFFFFL).toFloat() / 4294967296f
    }
}
