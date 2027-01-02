package com.postcardmemory.ui.gallery

import com.postcardmemory.data.Postcard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class MemoryScaleModelTest {
    private val utc = ZoneId.of("UTC")
    private val date = LocalDate.of(2026, 11, 1)
    private fun card(id: Long, captured: String, state: String = "NONE") =
        Postcard(id = id, imagePath = "/fake/$id", title = "test", capturedAt = Instant.parse(captured).toEpochMilli(), futureMailState = state)
    private val cards = listOf(
        card(1, "2025-12-31T15:30:00Z"), card(2, "2026-10-31T15:30:00Z"),
        card(3, "2026-11-30T23:30:00Z"), card(4, "2026-11-01T12:00:00Z", "SENT")
    )

    @Test fun allMeasuresOnlyOrdinaryPostcardsWithoutDateLimit() {
        assertEquals(listOf(1L, 2L, 3L), memoryScalePostcards(cards, MemoryScalePeriod.ALL, date, utc).map { it.id })
    }

    @Test fun yearAndMonthUseCapturedAtInSelectedZone() {
        assertEquals(listOf(2L, 3L), memoryScalePostcards(cards, MemoryScalePeriod.YEAR, date, utc).map { it.id })
        assertEquals(listOf(3L), memoryScalePostcards(cards, MemoryScalePeriod.MONTH, date, utc).map { it.id })
        val seoul = ZoneId.of("Asia/Seoul")
        assertEquals(listOf(1L, 2L, 3L), memoryScalePostcards(cards, MemoryScalePeriod.YEAR, date, seoul).map { it.id })
        assertEquals(listOf(2L), memoryScalePostcards(cards, MemoryScalePeriod.MONTH, date, seoul).map { it.id })
    }

    @Test fun periodSwitchesAndEmptyPeriodsDoNotRetainPreviousCount() {
        assertEquals(
            listOf(3, 1, 2, 0, 3),
            listOf(
                memoryScalePostcards(cards, MemoryScalePeriod.ALL, date, utc).size,
                memoryScalePostcards(cards, MemoryScalePeriod.MONTH, date, utc).size,
                memoryScalePostcards(cards, MemoryScalePeriod.YEAR, date, utc).size,
                memoryScalePostcards(cards, MemoryScalePeriod.MONTH, date.withMonth(9), utc).size,
                memoryScalePostcards(cards, MemoryScalePeriod.ALL, date, utc).size
            )
        )
    }

    @Test fun capacityBoundariesExtendWithoutTenThousandLimit() {
        val expected = mapOf(
            0 to 60L, 1 to 60L, 11 to 60L, 21 to 60L, 30 to 60L, 60 to 60L,
            61 to 100L, 100 to 100L, 101 to 200L, 125 to 200L, 500 to 500L,
            501 to 1000L, 1000 to 1000L, 10000 to 10000L, 10001 to 20000L,
            12500 to 20000L, Int.MAX_VALUE to 5000000000L
        )
        expected.forEach { (count, capacity) ->
            assertEquals("count=$count", capacity, memoryScaleCapacity(count))
        }
    }

    @Test fun tickLabelsFormatStandardAndLargeCapacitiesCleanly() {
        assertEquals("0", formatMemoryScaleTickLabel(0L))
        assertEquals("12", formatMemoryScaleTickLabel(12L))
        assertEquals("60", formatMemoryScaleTickLabel(60L))
        assertEquals("200", formatMemoryScaleTickLabel(200L))
        assertEquals("4,000", formatMemoryScaleTickLabel(4_000L))
        assertEquals("8,000", formatMemoryScaleTickLabel(8_000L))
        assertEquals("1만", formatMemoryScaleTickLabel(10_000L))
        assertEquals("1.2만", formatMemoryScaleTickLabel(12_000L))
        assertEquals("1.6만", formatMemoryScaleTickLabel(16_000L))
        assertEquals("2만", formatMemoryScaleTickLabel(20_000L))
        assertEquals("1억", formatMemoryScaleTickLabel(100_000_000L))
    }

    @Test fun finalPointerAndTrayMatchExactMeasurementForAllRequiredCounts() {
        for (count in listOf(0, 1, 11, 21, 30, 60, 61, 100, 125, 500, 1000, 10000, 12500, Int.MAX_VALUE)) {
            val ratio = count.toDouble() / memoryScaleCapacity(count)
            val frame = memoryScaleFrame(count, MEMORY_SCALE_DURATION_MS)
            assertTrue("count=$count", frame.finished)
            assertFalse("count=$count", frame.falling)
            assertEquals("count=$count", ratio.toFloat(), frame.pointerProgress, 0.00001f)
            assertEquals(
                "count=$count",
                MEMORY_SCALE_TOP_TICK_Y + MEMORY_SCALE_TICK_SPAN * ratio.toFloat(),
                frame.pointerY,
                0.0001f
            )
            assertEquals("count=$count", (MEMORY_SCALE_MAX_TRAY_Y * ratio).toFloat(), frame.trayY, 0.0001f)
            assertEquals("count=$count", count.coerceAtMost(12), frame.layers)
        }
    }

    @Test fun beforeContactNoLoadThenDirectCoilMovesTrayAndPointerInLockstep() {
        val before = memoryScaleFrame(21, MEMORY_SCALE_CONTACT_MS - 1)
        assertTrue(before.falling)
        assertEquals(0, before.layers)
        assertEquals(0f, before.trayY, 0f)
        assertEquals(MEMORY_SCALE_TOP_TICK_Y, before.pointerY, 0f)
        assertTrue(before.dropY < 0f)

        val contact = memoryScaleFrame(21, MEMORY_SCALE_CONTACT_MS)
        assertFalse(contact.falling)
        assertEquals(12, contact.layers)
        assertEquals(0f, contact.dropY, 0f)
        assertEquals(0f, contact.trayY, 0f)
        assertEquals(MEMORY_SCALE_TOP_TICK_Y, contact.pointerY, 0f)

        // 직결 코일(M-Direct): 받침대 침하 비율과 지침 진행 비율이 모든 시점에서 정확히 일치한다.
        for (t in MEMORY_SCALE_CONTACT_MS..MEMORY_SCALE_DURATION_MS step 25) {
            val f = memoryScaleFrame(21, t, motion = MemoryScaleMotion.DIRECT_COIL)
            assertEquals("t=$t", f.trayY / MEMORY_SCALE_MAX_TRAY_Y, f.pointerProgress, 0.0001f)
        }
    }

    @Test fun directCoilHasDampedOvershootWithinPhysicalSlotAndPistonLimits() {
        val target = memoryScaleFrame(30, MEMORY_SCALE_DURATION_MS)
        var maxPointerY = MEMORY_SCALE_TOP_TICK_Y
        val maxAllowedPointerY = (MEMORY_SCALE_TOP_TICK_Y + MEMORY_SCALE_TICK_SPAN * MEMORY_SCALE_MAX_OVERSHOOT_PROGRESS).toFloat()
        val maxAllowedTrayY = (MEMORY_SCALE_MAX_TRAY_Y * MEMORY_SCALE_MAX_OVERSHOOT_PROGRESS).toFloat()

        for (t in 0L..MEMORY_SCALE_DURATION_MS step 5) {
            val frame = memoryScaleFrame(30, t)
            maxPointerY = maxOf(maxPointerY, frame.pointerY)
            val full = memoryScaleFrame(60, t)
            assertTrue("full.pointerY=${full.pointerY}", full.pointerY in MEMORY_SCALE_TOP_TICK_Y..maxAllowedPointerY)
            assertTrue("full.trayY=${full.trayY}", full.trayY in 0f..maxAllowedTrayY)
        }
        assertTrue("자연스러운 감쇠 오버슈트 필요", maxPointerY > target.pointerY)
        assertTrue("과도한 튐 방지", maxPointerY < target.pointerY + 12f)
        assertEquals(target.pointerY, memoryScaleFrame(30, MEMORY_SCALE_DURATION_MS - 1).pointerY, 0.05f)
    }

    @Test fun legacyM0MotionRemainsAvailableAndSettlesToSameExactTarget() {
        val directFinal = memoryScaleFrame(21, MemoryScaleMotion.DIRECT_COIL.durationMs, motion = MemoryScaleMotion.DIRECT_COIL)
        val m0Final = memoryScaleFrame(21, MemoryScaleMotion.LEGACY_M0.durationMs, motion = MemoryScaleMotion.LEGACY_M0)
        assertEquals(directFinal, m0Final)
        val m0Mid = memoryScaleFrame(21, 500L, motion = MemoryScaleMotion.LEGACY_M0)
        assertFalse(m0Mid.finished)
        assertTrue(m0Mid.trayY > 0f)
        assertTrue(m0Mid.pointerY > MEMORY_SCALE_TOP_TICK_Y)
    }

    @Test fun reducedMotionImmediatelyUsesExactFinalPoseAtAnyElapsedTime() {
        for (count in listOf(0, 1, 11, 21, 60, 125, 12500)) {
            assertEquals(
                memoryScaleFrame(count, MEMORY_SCALE_DURATION_MS),
                memoryScaleFrame(count, 0L, reducedMotion = true)
            )
        }
    }

    @Test fun zeroAndNegativeInputsHaveNoFallingPileOrPointerMovement() {
        for (count in listOf(0, -1)) for (t in listOf(0L, 40L, 300L, 900L, MEMORY_SCALE_DURATION_MS)) {
            val frame = memoryScaleFrame(count, t)
            assertTrue(frame.finished)
            assertFalse(frame.falling)
            assertEquals(0, frame.layers)
            assertEquals(0f, frame.pointerProgress, 0f)
            assertEquals(MEMORY_SCALE_TOP_TICK_Y, frame.pointerY, 0f)
            assertEquals(0f, frame.trayY, 0f)
        }
    }

    @Test fun risingAndFallingCountsHaveNoHistoryDependentResult() {
        val counts = listOf(1, 12500, 21, 0, 125, 60, 1)
        val frames = counts.map { memoryScaleFrame(it, MEMORY_SCALE_DURATION_MS) }
        assertEquals(frames.first(), frames.last())
        assertEquals(MEMORY_SCALE_TOP_TICK_Y, frames[3].pointerY, 0f)
        assertEquals(12, frames[1].layers)
    }
}
