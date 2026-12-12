package com.postcardmemory.ui.fandeck

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList

/*
 * 나만의 견본지. 사용자가 고른 색을 담아 두는 종이(장당 7칸, 최대 3장 = 21색)로, 모든 색 선택
 * 기능이 함께 본다. 공통 200색 견본집은 이 종이 편집으로 절대 바뀌지 않는다.
 *
 * 160일차 범위: 앱 프로세스가 살아 있는 동안만 기억한다(세션 메모리). Room·편집 파일·DataStore·
 * SharedPreferences 같은 영구 저장은 승인 전이라 연결하지 않았다. 규칙은 [MySwatchRules]
 * (순수 함수)에, 상태 보관은 [MySwatchBook]에 나눠 두어 나중에 저장소만 바꿔 끼울 수 있게 했다.
 */

const val MY_SWATCHES_PER_STRIP = 7
const val MY_SWATCH_MAX_STRIPS = 3
const val MY_SWATCH_CAPACITY = MY_SWATCHES_PER_STRIP * MY_SWATCH_MAX_STRIPS

enum class MySwatchAddResult { ADDED, DUPLICATE, FULL }

object MySwatchRules {
    /** 담기. 같은 ARGB가 이미 있으면 그대로, 가득 찼으면 그대로. 담은 순서를 지킨다(정렬하지 않는다). */
    fun add(current: List<Long>, argb: Long): Pair<List<Long>, MySwatchAddResult> =
        when {
            argb in current -> current to MySwatchAddResult.DUPLICATE
            current.size >= MY_SWATCH_CAPACITY -> current to MySwatchAddResult.FULL
            else -> (current + argb) to MySwatchAddResult.ADDED
        }

    /** 고른 색 하나만 뺀다. */
    fun remove(current: List<Long>, argb: Long): List<Long> = current.filterNot { it == argb }

    /**
     * 화면에 보일 종이들. 7칸씩 끊고, 마지막 종이가 가득 찼으며 3장 미만이면 빈 종이를 하나 더 둔다
     * (빈 칸 = "지금 색 담기" 자리). 담은 색이 없어도 빈 종이 한 장은 늘 보인다.
     */
    fun strips(colors: List<Long>): List<List<Long>> {
        val out = colors.chunked(MY_SWATCHES_PER_STRIP).toMutableList()
        if ((out.isEmpty() || out.last().size == MY_SWATCHES_PER_STRIP) && out.size < MY_SWATCH_MAX_STRIPS) {
            out += emptyList<Long>()
        }
        return out
    }
}

/** 앱 세션 공통 상태. 도구를 바꾸거나 견본집을 닫았다 열어도 그대로다. */
object MySwatchBook {
    private val _colors: SnapshotStateList<Long> = mutableStateListOf()
    val colors: List<Long> get() = _colors

    fun add(argb: Long): MySwatchAddResult {
        val (next, result) = MySwatchRules.add(_colors.toList(), argb)
        if (result == MySwatchAddResult.ADDED) _colors.add(next.last())
        return result
    }

    fun remove(argb: Long) {
        _colors.removeAll { it == argb }
    }

    /** 테스트 전용 초기화. */
    internal fun clearForTest() = _colors.clear()
}
