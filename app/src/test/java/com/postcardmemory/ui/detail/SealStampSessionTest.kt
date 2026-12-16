package com.postcardmemory.ui.detail

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SealStampSessionTest {

    private val ink = 0xFF2B4C7EL

    @Test
    fun oneStamp_createsExactlyOneSeal_evenIfContactFiresTwice() {
        val session = SealStampSession()
        session.startAiming(SealType.HEART, ink, Offset(100f, 120f))
        assertTrue(session.beginStamp())

        val first = session.takeContactSeal(baseSealSidePx = 50f)
        val second = session.takeContactSeal(baseSealSidePx = 50f)

        assertNotNull(first)
        assertNull(second)
        assertEquals(first!!.id, session.finish())
    }

    @Test
    fun repeatedStampTaps_startOnlyOneHand() {
        val session = SealStampSession()
        session.startAiming(SealType.STAR, ink, Offset(10f, 10f))

        assertTrue(session.beginStamp())
        assertFalse(session.beginStamp())
        assertFalse(session.beginStamp())
        // 손이 움직이는 중에는 새 조준도, 취소도 끼어들지 못한다.
        assertFalse(session.startAiming(SealType.HEART, ink, Offset.Zero))
        assertFalse(session.cancelAiming())
        assertTrue(session.isStamping)
    }

    @Test
    fun cancelWhileAiming_createsNothing() {
        val session = SealStampSession()
        session.startAiming(SealType.AIR_MAIL, ink, Offset(40f, 40f))

        assertTrue(session.cancelAiming())

        assertEquals(SealStampPhase.Idle, session.phase)
        assertNull(session.takeContactSeal(baseSealSidePx = 90f))
        assertFalse(session.beginStamp())
    }

    @Test
    fun finish_clearsTransientState() {
        val session = SealStampSession()
        session.startAiming(SealType.CIRCLE_POSTMARK, ink, Offset(0f, 0f))
        session.beginStamp()
        session.takeContactSeal(baseSealSidePx = 90f)

        session.finish()

        assertEquals(SealStampPhase.Idle, session.phase)
        assertFalse(session.isAiming)
        assertFalse(session.isStamping)
    }

    @Test
    fun stampedSeal_isCenteredOnAimPoint_withChosenTypeColorAndDefaultScale() {
        val session = SealStampSession()
        session.startAiming(SealType.CIRCLE_POSTMARK, ink, Offset(0f, 0f))
        session.moveAim(Offset(200f, 150f))
        session.beginStamp()
        // 손이 출발한 뒤의 조준 이동·회전은 무시된다(찍히는 자리가 흔들리지 않음).
        session.moveAim(Offset(5f, 5f))
        session.transformAim(zoom = 2f, rotationChange = 30f)

        val seal = session.takeContactSeal(baseSealSidePx = 60f)!!

        assertEquals(Offset(170f, 120f), seal.offset)
        assertEquals(SealType.CIRCLE_POSTMARK, seal.type)
        assertEquals(ink, seal.colorArgb)
        assertEquals(SealType.CIRCLE_POSTMARK.defaultScale, seal.scale)
        assertEquals(0f, seal.rotationDegrees)
    }

    @Test
    fun aimedScaleAndRotation_carryIntoStampedSeal_andCenterStaysOnAimPoint() {
        val session = SealStampSession()
        session.startAiming(SealType.DOG_PAW, ink, Offset(200f, 150f))
        session.transformAim(zoom = 2f, rotationChange = 25f)
        session.transformAim(zoom = 1f, rotationChange = 200f)
        session.beginStamp()

        val seal = session.takeContactSeal(baseSealSidePx = 100f)!!

        val expectedScale = SealType.DOG_PAW.defaultScale * 2f
        assertEquals(expectedScale, seal.scale, 0.0001f)
        // 25 + 200 = 225° → 같은 방향의 -135°로 정규화.
        assertEquals(-135f, seal.rotationDegrees, 0.0001f)
        val side = 100f * expectedScale
        assertEquals(200f - side / 2f, seal.offset!!.x, 0.001f)
        assertEquals(150f - side / 2f, seal.offset.y, 0.001f)
    }

    @Test
    fun aimScale_isClampedToSealEditRange() {
        val session = SealStampSession()
        session.startAiming(SealType.CIRCLE_POSTMARK, ink, Offset.Zero)

        session.transformAim(zoom = 100f, rotationChange = 0f)
        assertEquals(3f, (session.phase as SealStampPhase.Aiming).scale)

        session.transformAim(zoom = 0.001f, rotationChange = 0f)
        assertEquals(0.5f, (session.phase as SealStampPhase.Aiming).scale)
    }

    @Test
    fun previewSealId_isTheStampedSealId_soInkWearPreviewMatches() {
        val session = SealStampSession()
        session.startAiming(SealType.HEART, ink, Offset(50f, 50f))
        val previewId = (session.phase as SealStampPhase.Aiming).sealId
        session.beginStamp()

        val seal = session.takeContactSeal(baseSealSidePx = 90f)!!

        assertEquals(previewId, seal.id)
    }

    @Test
    fun stampedSeal_serializesLikeAnyOtherSeal_noTransientFields() {
        val session = SealStampSession()
        session.startAiming(SealType.WAVE_CANCEL, ink, Offset(80f, 80f))
        session.beginStamp()
        val seal = session.takeContactSeal(baseSealSidePx = 90f)!!

        val restored = deserializePostcardSealItem(seal.serialize())

        assertEquals(seal, restored)
    }

    @Test
    fun aimPoint_isClampedInsidePostcard() {
        val size = IntSize(300, 300)

        assertEquals(Offset(0f, 300f), clampStampCenter(Offset(-20f, 999f), size))
        assertEquals(Offset(150f, 10f), clampStampCenter(Offset(150f, 10f), size))
    }

    private val card = IntSize(300, 400)

    @Test
    fun droppingInsideThePostcard_stampsExactlyThereOnce() {
        val session = SealStampSession()
        session.startAiming(SealType.HEART, ink, Offset(150f, 200f))
        session.transformAim(zoom = 2f, rotationChange = 30f)
        session.startDrag(Offset(100f, 700f), Offset.Zero, card)
        assertEquals("엽서 밖에서는 십자가 그대로", Offset(150f, 200f), (session.phase as SealStampPhase.Aiming).center)
        session.dragTo(Offset(80f, 90f), card)
        assertEquals(Offset(80f, 90f), (session.phase as SealStampPhase.Aiming).center)

        assertTrue(session.dropDrag(card))
        assertFalse("두 번 놓이지 않는다", session.dropDrag(card))
        assertNull(session.dragContact)
        assertTrue((session.phase as SealStampPhase.Stamping).fromDrag)
        val seal = session.takeContactSeal(baseSealSidePx = 50f)!!
        val half = 50f * seal.scale / 2f
        assertEquals(80f, seal.offset!!.x + half, 0.001f)
        assertEquals(90f, seal.offset!!.y + half, 0.001f)
        assertEquals("크기·각도는 잡아 둔 그대로", 30f, seal.rotationDegrees, 0.001f)
        assertNull(session.takeContactSeal(baseSealSidePx = 50f))
    }

    @Test
    fun droppingOutside_orCancelling_stampsNothingAndKeepsHolding() {
        val session = SealStampSession()
        session.startAiming(SealType.HEART, ink, Offset(150f, 200f))
        session.startDrag(Offset(100f, 100f), Offset.Zero, card)
        session.dragTo(Offset(100f, 401f), card)
        assertFalse(session.dropDrag(card))
        assertTrue("계속 들고 있다", session.isAiming)
        session.startDrag(Offset(100f, 100f), Offset.Zero, card)
        session.cancelDrag()
        assertTrue(session.isAiming)
        session.startDrag(Offset(100f, 100f), Offset.Zero, card)
        assertTrue(session.cancelAiming())
        assertNull("내려놓으면 끌기도 끝난다", session.dragContact)
        session.dragTo(Offset(10f, 10f), card)
        assertFalse(session.dropDrag(card))
    }

    @Test
    fun changingInkWhileHolding_keepsPlaceSizeAndAngle() {
        val session = SealStampSession()
        session.startAiming(SealType.HEART, ink, Offset(50f, 60f))
        session.transformAim(zoom = 1.5f, rotationChange = 10f)
        val before = session.phase as SealStampPhase.Aiming
        session.updateInk(0xFF112233L)
        assertEquals(before.copy(colorArgb = 0xFF112233L), session.phase)
    }

    @Test
    fun largeMarkIsHiddenOnlyWhilePressedAndMiniMarkNever() {
        for (type in SealType.entries) {
            val s = SealStampSession()
            s.startAiming(type, 0xFF252525L, Offset(100f, 100f))
            assertTrue(s.beginStamp())
            val seal = s.takeContactSeal(90f)!!
            assertEquals("$type: 닿는 순간 도장 데이터는 이미 있다", type, seal.type)
            assertEquals("$type: 눌린 동안", !type.isMiniStamp, s.isMarkHidden(seal.id))
            assertFalse("다른 도장은 가리지 않는다", s.isMarkHidden("other"))
            s.release()
            assertFalse("$type: 떼면 보인다", s.isMarkHidden(seal.id))
            assertEquals(seal.id, s.finish())
            assertFalse(s.isMarkHidden(seal.id))
        }
        // 떼기 전에 끝나도 계속 가려진 채 남지 않는다
        val s = SealStampSession()
        s.startAiming(SealType.STAR, 0xFF252525L, Offset.Zero)
        s.beginStamp()
        val id = s.takeContactSeal(90f)!!.id
        s.finish()
        assertFalse(s.isMarkHidden(id))
    }

    @Test
    fun dragApproachGrowsFromPickupToThePostcardEdgeAndStaysFullInside() {
        val card = IntSize(300, 300)
        val s = SealStampSession()
        s.startAiming(SealType.AIR_MAIL, 0xFF252525L, Offset(150f, 150f))
        s.startDrag(Offset(150f, 500f), Offset.Zero, card, benchPxPerMm = 2f)
        assertEquals(0f, s.dragApproach, 0.001f)
        assertEquals(2f, s.dragBenchPxPerMm, 0f)
        var previous = 0f
        for (y in 500 downTo 300 step 10) {
            s.dragTo(Offset(150f, y.toFloat()), card)
            assertTrue("다가갈수록 커진다", s.dragApproach >= previous)
            assertTrue("한 번에 튀지 않는다", s.dragApproach - previous < 0.1f)
            previous = s.dragApproach
        }
        assertEquals(1f, s.dragApproach, 0.001f)
        s.dragTo(Offset(150f, 120f), card)
        assertEquals("엽서 안에서는 찍을 크기 그대로", 1f, s.dragApproach, 0.001f)
        s.dragTo(Offset(150f, 600f), card)
        assertEquals("집은 자리보다 내려가도 작업대보다 작아지지 않는다", 0f, s.dragApproach, 0.001f)
    }
}
