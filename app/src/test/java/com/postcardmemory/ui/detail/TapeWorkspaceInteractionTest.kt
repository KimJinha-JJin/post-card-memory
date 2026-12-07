package com.postcardmemory.ui.detail

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import androidx.compose.runtime.MonotonicFrameClock

class TapeWorkspaceInteractionTest {
    @Test fun liftTargetUsesSlotPitchScrollAndClamps(){
        val first=TapeBoxGeometry.rollX(0,0f)
        assertEquals(0,tapeLiftTargetIndex(first,0f,3));assertEquals(1,tapeLiftTargetIndex(first+58f,0f,3))
        assertEquals(0,tapeLiftTargetIndex(first+28f,0f,3));assertEquals(1,tapeLiftTargetIndex(first+30f,0f,3))
        assertEquals(1,tapeLiftTargetIndex(first,58f,3))
        assertEquals(0,tapeLiftTargetIndex(-100f,0f,3));assertEquals(2,tapeLiftTargetIndex(1000f,0f,3));assertEquals(0,tapeLiftTargetIndex(1000f,0f,0))
    }
    @Test fun liftTargetHoldsCurrentSlotNearBoundary(){
        val first=TapeBoxGeometry.rollX(0,0f);val slot=TapeBoxGeometry.SLOT
        assertEquals("반 칸 살짝 넘어도 유지",0,tapeLiftTargetIndex(first+slot*.6f,0f,3,0))
        assertEquals("여유를 넘으면 이동",1,tapeLiftTargetIndex(first+slot*.75f,0f,3,0))
        assertEquals("되돌아갈 때도 같은 여유",1,tapeLiftTargetIndex(first+slot*.4f,0f,3,1))
        assertEquals(0,tapeLiftTargetIndex(first+slot*.25f,0f,3,1))
        assertEquals("한 번에 여러 칸",2,tapeLiftTargetIndex(first+slot*2f,0f,3,0))
    }
    @Test fun liftLocksOtherActionsAndInvalidationDropsIt(){
        val s=TapeWorkspaceInteraction();assertFalse(s.locked)
        s.lift=TapeLift(1,"a",29.8f);assertTrue("띄운 동안 도크·다른 사용 잠금",s.locked)
        s.invalidate();assertNull(s.lift);assertFalse(s.locked)
    }
    @Test fun releaseThresholdIsInclusiveSixtyAndCancelAlwaysWins(){
        assertFalse(tapePullShouldUse(59.99f,false));assertTrue(tapePullShouldUse(60f,false));assertTrue(tapePullShouldUse(120f,false))
        assertFalse(tapePullShouldUse(120f,true));assertFalse(tapePullShouldUse(0f,false))
        // 기준을 넘긴 뒤 다시 올려 놓으면 놓는 순간 값만 본다.
        assertFalse(tapePullShouldUse(maxOf(0f,80f-40f),false))
    }
    @Test fun reorderMoveKeepsEveryIdOnceAndIgnoresStaleIds(){
        val o=listOf("a","b","c","d")
        assertEquals(listOf("b","c","a","d"),movedTapeOrder(o,"a",2))
        assertEquals(listOf("d","a","b","c"),movedTapeOrder(o,"d",-5))
        assertEquals(listOf("a","b","d","c"),movedTapeOrder(o,"c",99))
        assertSame(o,movedTapeOrder(o,"x",0));assertSame(o,movedTapeOrder(o,"b",1))
        listOf(0,1,2,3).forEach {to->o.forEach {id->val m=movedTapeOrder(o,id,to);assertEquals(o.sorted(),m.sorted());assertEquals(to,m.indexOf(id))}}
    }
    @Test fun returnTimingIncludesIndependentSettle(){assertEquals(299,tapeReturnDuration(60f));assertEquals(420,tapeReturnDuration(1000f));assertEquals(560,tapeReturnDuration(1000f)+140)}
    @Test fun settleHasNoJumpAtEitherEnd(){assertEquals(9f,tapeSettleLength(0f),0f);assertEquals(12f,tapeSettleLength(1f),0f);assertEquals(11.25f,tapeSettleLength(.5f),0f)}
    @Test fun directionChoosesAxisAndOnlyDownOnRollPulls(){assertEquals(TapeGestureDirection.Pending,tapeDirection(Offset(2f,3f),8f,true));assertEquals(TapeGestureDirection.Horizontal,tapeDirection(Offset(20f,10f),8f,true));assertEquals(TapeGestureDirection.Pull,tapeDirection(Offset(1f,20f),8f,true));assertEquals(TapeGestureDirection.Vertical,tapeDirection(Offset(1f,-20f),8f,true));assertEquals(TapeGestureDirection.Vertical,tapeDirection(Offset(1f,20f),8f,false))}
    @Test fun hitOrderIsReverseRenderOrderAndAccountsForRotation(){val a=MaskingTapeItem(id="a",style=MaskingTapeStyle.MINT_CHECK,offset=Offset(50f,50f),rotationDegrees=90f);val b=a.copy(id="b");assertEquals(listOf("b","a"),tapeHitCandidates(Offset(100f,70f),listOf(a,b),mapOf("a" to IntSize(100,40),"b" to IntSize(100,40)),IntSize(300,300),1f))}
    @Test fun repeatedHitCyclesAndChangedContentResets(){val c=TapeHitCycle();assertEquals("b",c.select(Offset.Zero,listOf("b","a"),1f));assertEquals("a",c.select(Offset(5f,0f),listOf("b","a"),1f));assertEquals("b",c.select(Offset(30f,0f),listOf("b","a"),1f));assertNull(c.select(Offset.Zero,emptyList(),1f));assertEquals("a",c.select(Offset.Zero,listOf("a"),1f))}
    @Test fun invalidationClearsSelectionAndPendingExecution(){val s=TapeWorkspaceInteraction();s.selectedKey="a";s.busy=true;val old=s.generation;s.invalidate();assertTrue(s.generation>old);assertNull(s.selectedKey);assertFalse(s.locked)}
    @Test fun reducedMotionExecutesOnceAfterClearingPull()=runBlocking {
        val s=TapeWorkspaceInteraction();s.pull=TapePullFrame(0,0,TapeRollDesign.from(MaskingTapeItem(style=MaskingTapeStyle.MINT_CHECK)),Offset.Zero,29.8f)
        var calls=0;s.returnPull(true,true){assertNull(s.pull);calls++};s.returnPull(true,true){calls++};assertEquals(1,calls)
    }
    @Test fun cancellationReturnNeverUsesAndInvalidationBlocksAnimationCompletion()=runBlocking {
        val s=TapeWorkspaceInteraction();val d=TapeRollDesign.from(MaskingTapeItem(style=MaskingTapeStyle.MINT_CHECK))
        s.pull=TapePullFrame(0,0,d,Offset.Zero,29.8f);var calls=0;s.returnPull(false,true){calls++};assertEquals(0,calls)
        s.pull=TapePullFrame(0,0,d,Offset.Zero,29.8f).apply {length=100f}
        val clock=object:MonotonicFrameClock {var time=0L
            override suspend fun <R> withFrameNanos(onFrame:(Long)->R):R {time+=16_000_000;if(time==64_000_000L)s.invalidate();return onFrame(time)}
        }
        withContext(clock){s.returnPull(true,false){calls++}}
        assertEquals(0,calls);assertNull(s.pull)
    }
}
