package com.postcardmemory.ui.detail.stickerpaper

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/*
 * 166일차 종이 스티커를 손으로 쓸어 붙이는 계산. 종이를 펼치고 그림자를 놓는 일은 박리와 같은 StickerPeelSurface가 하고,
 * 여기서는 (1) 엽서에 닿은 선과 들린 종이의 모양, (2) 손 입력에 따른 접촉 진행만 정한다.
 *
 * 떼기를 거꾸로 돌린 것이 아니다. 닿은 선은 앞으로만 가고(접착제는 되돌아가지 않는다),
 * 손을 놓으면 거기까지 붙은 채로 남는다. 들린 쪽은 인쇄면이 보이게 완만하게 떠 있다.
 */
/** 닿은 선이 지나는 u 범위([from]~[to])와 붉은 끝에 해당하는 종이 끝([tip]). */
internal data class StickerAttachSpan(val from: Double, val to: Double, val tip: Double) {
    val travel get() = to - from

    /** 짧은 스티커에서도 접촉선이 되돌아가지 않는 휨. */
    val bow get() = min(StickerAttachGeometry.BOW, travel / 8)

    companion object {
        /** 승인된 딸기 실험의 값. */
        val SHEET = StickerAttachSpan(StickerAttachGeometry.FROM, StickerAttachGeometry.TO, 58.0)

        fun of(surface: StickerPeelSurface) =
            StickerAttachSpan(surface.alongMin - 4, surface.alongMax + 8, surface.alongMax)
    }
}

internal object StickerAttachGeometry {
    /** 닿은 선이 지나는 u 범위. 잎 끝 바깥에서 시작해 붉은 끝을 넘어간다. */
    const val FROM = -62.0
    const val TO = 66.0
    const val TRAVEL = TO - FROM

    /** 누르는 손가락이 지나는 가운데가 먼저 닿고 양옆이 조금 뒤따른다. */
    const val BOW = 8.0

    /** 떠 있을 때의 높이와, 바로 위가 아니라 살짝 비껴 들고 있는 거리. */
    const val HOVER_HEIGHT = 9.0
    const val HOVER_SLIDE = -4.0

    const val RISE = 30.0
    const val TILT = 1.0

    /** 폭 [across] 자리에서 엽서에 붙은 부분이 끝나는 u. [contact]가 늘면 어느 폭에서도 늘기만 한다. */
    fun root(contact: Double, across: Double, span: StickerAttachSpan = StickerAttachSpan.SHEET): Double {
        val side = min(1.0, abs(across) / 50)
        return span.from + span.travel * contact - span.bow * side * side * 4 * contact * (1 - contact)
    }

    /** 아직 들린 길이가 짧을수록 덜 들린다 — 남은 종이가 없으면 높이도 0으로 이어진다. */
    fun tilt(root: Double, tip: Double = StickerAttachSpan.SHEET.tip) = TILT * ((tip - root) / 60).coerceIn(0.0, 1.0)

    /** 접촉선에서는 엽서와 나란하고(0), 완만히 올라갔다가 손에 들린 끝으로 갈수록 다시 눕는다. */
    fun turn(length: Double, tilt: Double) =
        tilt * ((length / RISE).coerceIn(0.0, 1.0) - .6 * ((length - 38) / 62).coerceIn(0.0, 1.0))
}

internal class StickerAttachBend(
    private val contact: Double,
    hover: Double,
    private val span: StickerAttachSpan = StickerAttachSpan.SHEET
) : StickerBend {
    override val slide = StickerAttachGeometry.HOVER_SLIDE * hover
    override val height = StickerAttachGeometry.HOVER_HEIGHT * hover

    // 왼쪽 위 빛. 접촉선 바로 앞은 살짝 밝고 가파르게 선 자리는 어두워져 굴곡이 읽힌다
    override val ambient = .35
    override val facing = .65
    override val rising = .2

    override fun root(across: Double) = StickerAttachGeometry.root(contact, across, span)

    override fun radius(across: Double) = StickerAttachGeometry.tilt(root(across), span.tip)

    override fun turn(length: Double, radius: Double) = StickerAttachGeometry.turn(length, radius)
}

/**
 * 손 입력 → 부착 진행. 스티커를 누르면 잎 끝이 내려와 닿고, 붉은 끝 쪽으로 쓸면 그만큼 붙는다.
 * 좌표는 스티커 중심 기준 장면 단위다.
 */
internal class StickerAttachSession(private val span: StickerAttachSpan = StickerAttachSpan.SHEET) {
    /** 1이면 엽서 위에 떠 있고 0이면 닿았다. 닿기 전에는 [contact]가 움직이지 않는다. */
    var hover = 1.0
        private set

    /** 붙은 정도(0~1). 초기화 말고는 줄지 않는다. */
    var contact = 0.0
        private set
    var target = 0.0
        private set
    val complete get() = contact == 1.0

    /** 완전 부착으로 넘어간 횟수 — 한 번 붙이는 동안 한 번만 는다. */
    var completions = 0
        private set

    private var gripId: Long? = null
    private var gripAlong = 0.0
    private var gripContact = 0.0
    val held get() = gripId != null
    private val hoverTarget get() = if (held || target > 0) 0.0 else 1.0
    val moving get() = hover != hoverTarget || contact != target || (held && target < EDGE)

    fun press(id: Long, x: Double, y: Double, onSticker: Boolean): Boolean {
        if (held || target == 1.0 || !onSticker) return false
        gripId = id
        gripAlong = StickerPeelGeometry.alongPeel(x, y)
        gripContact = max(target, EDGE)
        return true
    }

    fun drag(id: Long, x: Double, y: Double) {
        if (gripId != id) return
        val swept = (StickerPeelGeometry.alongPeel(x, y) - gripAlong) / span.travel
        // 아직 떠 있으면 손가락만 옮겨 간 것이다. 쓸어 간 자리는 종이가 닿은 뒤에 따라 붙는다
        val reach = gripContact + swept
        if (swept > 0) target = max(target, if (reach >= LAST) 1.0 else reach)
    }

    /** 손을 떼거나 터치가 취소됨. 닿은 만큼은 붙은 채로 남고, 닿기 전이었으면 다시 떠오른다. */
    fun lift(id: Long) {
        if (gripId == id) gripId = null
    }

    fun cancel() {
        if (!held) return
        gripId = null
        // 시스템이 거둔 터치로는 더 붙이지 않는다
        target = contact
    }

    /** 손으로 쓸 수 없는 사용자(TalkBack)를 위한 한 번에 붙이기. */
    fun attachAll() {
        target = 1.0
    }

    fun reset() {
        gripId = null
        hover = 1.0
        contact = 0.0
        target = 0.0
    }

    /** 한 프레임 진행. 더 움직일 것이 남았으면 true. */
    fun advance(dtMs: Double, reducedMotion: Boolean = false): Boolean {
        val dt = min(StickerPeelSession.MAX_FRAME_MS, dtMs)
        hover += (hoverTarget - hover) * if (reducedMotion) 1.0 else 1 - exp(-dt / LAND_MS)
        if (abs(hover - hoverTarget) < .02) hover = hoverTarget
        if (hover == 0.0) {
            if (held && target < EDGE) target = EDGE
            val gap = target - contact
            // 휙 쓸어도 종이가 한순간에 납작해지지 않게 붙는 속도에 끝이 있다
            contact += if (reducedMotion) gap else min(gap * (1 - exp(-dt / PRESS_MS)), dt / SWEEP_MS)
            if (target - contact < .002) contact = target
            if (complete && gap > 0) completions++
        }
        return moving
    }

    companion object {
        /** 누르기만 해도 잎 끝이 이만큼 붙는다. */
        const val EDGE = .12

        /** 여기를 지나 쓸면 남은 끝자락은 저절로 마저 눕는다. */
        const val LAST = .9
        const val LAND_MS = 42.0
        const val PRESS_MS = 38.0
        const val SWEEP_MS = 420.0
    }
}
