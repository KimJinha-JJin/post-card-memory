package com.postcardmemory.ui.fandeck

/*
 * 팬덱에 실제로 꿰는 장 목록과, 화면의 한 점이 무엇을 눌렀는지 판정하는 순수 계산.
 * 장 순서: 공통 견본집 35장 → 나만의 견본지(1~3장) → 표지(맨 위).
 */

data class FanDeckStripModel(
    val kind: FanDeckStripKind,
    val name: String,
    val colors: List<Long>,
    val colorNames: List<String>,
    /** 나만의 견본지 마지막 장의 "지금 색 담기" 빈 칸이 보이는지. */
    val hasAddSlot: Boolean = false
)

const val MY_SWATCH_COLOR_NAME = "내 색"

fun buildFanDeckStrips(mySwatches: List<Long>): List<FanDeckStripModel> {
    val common = COMMON_FAN_DECK_STRIPS.map { s ->
        FanDeckStripModel(FanDeckStripKind.COMMON, s.name, s.swatches.map { it.argb }, s.swatches.map { it.name })
    }
    val mineStrips = MySwatchRules.strips(mySwatches)
    val mine = mineStrips.mapIndexed { k, colors ->
        FanDeckStripModel(
            kind = FanDeckStripKind.MINE,
            name = if (k == 0) "나만의 견본지" else "나만의 견본지 ${k + 1}",
            colors = colors,
            colorNames = colors.map { MY_SWATCH_COLOR_NAME },
            hasAddSlot = k == mineStrips.lastIndex && colors.size < MY_SWATCHES_PER_STRIP
        )
    }
    val cover = FanDeckStripModel(FanDeckStripKind.COVER, "색 견본집", emptyList(), emptyList())
    return common + mine + cover
}

/** 펼칠 때 가운데 둘 장: 지금 색이 있는 공통 장 → 나만의 견본지 → 없으면 표지. */
fun focusStripFor(strips: List<FanDeckStripModel>, argb: Long): Int {
    strips.indexOfFirst { it.kind == FanDeckStripKind.COMMON && argb in it.colors }.takeIf { it >= 0 }?.let { return it }
    strips.indexOfFirst { it.kind == FanDeckStripKind.MINE && argb in it.colors }.takeIf { it >= 0 }?.let { return it }
    return strips.lastIndex
}

/** 색 이름(공통 견본 → 내 색 → 견본 밖 색). 이름은 겹칠 수 있어 늘 HEX와 함께 쓴다. */
fun fanDeckColorName(argb: Long, mySwatches: List<Long>): String =
    commonFanDeckSwatchName(argb) ?: if (argb in mySwatches) MY_SWATCH_COLOR_NAME else "견본 밖 색"

sealed interface FanDeckHit {
    data class Swatch(val strip: Int, val slot: Int, val argb: Long, val mine: Boolean) : FanDeckHit
    data object Initial : FanDeckHit
    data object Free : FanDeckHit
    data object Add : FanDeckHit
    data object Current : FanDeckHit
    data class Paper(val strip: Int) : FanDeckHit
}

/**
 * 회전축 기준 (dx, dy) dp 점의 누름 판정. 맨 위 장만 보므로 다른 장에 가려진 색은 잡히지 않는다.
 * null = 견본집 밖(빈 곳).
 */
fun fanDeckHitAt(
    motion: FanDeckMotion,
    strips: List<FanDeckStripModel>,
    dx: Float,
    dy: Float,
    editMode: Boolean
): FanDeckHit? {
    val i = topStripAt(motion, dx, dy) ?: return null
    val strip = strips.getOrNull(i) ?: return FanDeckHit.Paper(i)
    val (_, ly) = toStripLocal(dx, dy, motion.angles[i], motion.scaleX(), motion.scaleY())
    val slot = slotAt(motion.layout, ly) ?: return FanDeckHit.Paper(i)
    return when (strip.kind) {
        FanDeckStripKind.COVER -> when (slot) {
            FanDeckCoverSlots.CURRENT_FIRST, FanDeckCoverSlots.CURRENT_FIRST + 1 -> FanDeckHit.Current
            FanDeckCoverSlots.INITIAL -> FanDeckHit.Initial
            FanDeckCoverSlots.FREE -> FanDeckHit.Free
            else -> FanDeckHit.Paper(i)
        }
        FanDeckStripKind.MINE -> when {
            slot < strip.colors.size -> FanDeckHit.Swatch(i, slot, strip.colors[slot], mine = true)
            slot == strip.colors.size && strip.hasAddSlot && !editMode -> FanDeckHit.Add
            else -> FanDeckHit.Paper(i)
        }
        FanDeckStripKind.COMMON ->
            if (slot < strip.colors.size) FanDeckHit.Swatch(i, slot, strip.colors[slot], mine = false) else FanDeckHit.Paper(i)
    }
}

/**
 * 칸이 얼마나 보이는지(0~1): 칸 안 5×6 점 중 그 장이 맨 위인 점의 비율. 접근성 목록과 테스트가 쓴다.
 */
fun fanDeckSlotVisibility(motion: FanDeckMotion, strip: Int, slot: Int): Float {
    val l = motion.layout
    var hit = 0
    var n = 0
    for (a in 0 until 5) for (b in 0 until 6) {
        val lx = -l.chipWidth / 2 + l.chipWidth * (a + 0.5f) / 5
        val ly = l.slotTop(slot) + l.chipHeight * (b + 0.5f) / 6
        val (dx, dy) = fromStripLocal(lx, ly, motion.angles[strip], motion.scaleX(), motion.scaleY())
        n++
        if (topStripAt(motion, dx, dy) == strip) hit++
    }
    return hit.toFloat() / n
}
