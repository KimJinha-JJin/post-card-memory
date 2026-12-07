package com.postcardmemory.ui.detail

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Job
import kotlin.math.*

internal const val TAPE_PULL_THRESHOLD_DP = 60f
/** 손을 놓는 순간의 추가 풀림량만 본다. 기준을 넘겼다가 되돌려 놓거나 취소되면 사용하지 않는다. */
internal fun tapePullShouldUse(extraDp: Float, cancelled: Boolean) = !cancelled && extraDp >= TAPE_PULL_THRESHOLD_DP
/** 재정렬 모드의 한 칸 이동. 없는 ID·같은 자리는 그대로 두고 ID 중복·누락을 만들지 않는다. */
internal fun movedTapeOrder(order: List<String>, id: String, to: Int): List<String> {
    val from=order.indexOf(id)
    if(from<0)return order
    val target=to.coerceIn(0,order.lastIndex)
    if(from==target)return order
    return order.toMutableList().apply {add(target,removeAt(from))}
}
internal fun tapeReturnDuration(pulledDp: Float) = min(260f + max(0f,pulledDp)*.65f,420f).roundToInt()
internal fun tapeSettleLength(progress: Float) = 12f-3f*(1-progress.coerceIn(0f,1f)).pow(2)
internal enum class TapeGestureDirection { Pending, Horizontal, Pull, Vertical, Cancelled, Lifted }
internal fun tapeDirection(delta: Offset, slop: Float, onRoll: Boolean): TapeGestureDirection = when {
    delta.getDistance()<slop -> TapeGestureDirection.Pending
    abs(delta.x)>abs(delta.y) -> TapeGestureDirection.Horizontal
    delta.y>0 && onRoll -> TapeGestureDirection.Pull
    else -> TapeGestureDirection.Vertical
}

internal class TapePullFrame(val box: Int,val index: Int,val design: TapeRollDesign,val origin: Offset,val rollX: Float) {
    var length by mutableStateOf(12f)
    var returning by mutableStateOf(false)
}

/** 길게 눌러 띄운 나만의 테이프 롤. [x]는 상자 기준 롤 왼쪽 dp, [progress]는 떠오름 0..1. */
internal class TapeLift(val box: Int, val key: String, x: Float) {
    var x by mutableFloatStateOf(x)
    var progress by mutableFloatStateOf(0f)
}

/**
 * 띄운 롤의 왼쪽 x에서 놓일 칸. 칸 경계(반 칸)를 [TAPE_LIFT_HYSTERESIS]만큼 더 넘어야 바뀌어
 * 경계에서 손가락이 조금 떨려도 순서가 왔다 갔다 하지 않는다. [current]가 없으면(-1) 가장 가까운 칸.
 */
internal fun tapeLiftTargetIndex(rollLeftDp: Float, scrollDp: Float, count: Int, current: Int = -1): Int {
    val last = max(0, count - 1)
    val p = (rollLeftDp + scrollDp - TapeBoxGeometry.rollX(0, 0f)) / TapeBoxGeometry.SLOT
    if (current in 0..last && abs(p - current) < .5f + TAPE_LIFT_HYSTERESIS) return current
    return p.roundToInt().coerceIn(0, last)
}

internal const val TAPE_LIFT_HYSTERESIS = .2f

/** 엽서/파일과 독립적인 화면 세션. 무효화 뒤 animation completion은 사용을 실행하지 않는다. */
internal class TapeWorkspaceInteraction {
    var pull by mutableStateOf<TapePullFrame?>(null)
    var selectedBox by mutableStateOf<Int?>(null)
    var selectedKey by mutableStateOf<String?>(null)
    var arranging by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var pickingPhoto = false
    var command by mutableStateOf<String?>(null)
    var lift by mutableStateOf<TapeLift?>(null)
    var generation = 0; private set
    var job: Job? = null
    val locked get() = busy || pull?.returning==true || lift!=null
    fun clearSelection(){selectedBox=null;selectedKey=null}
    fun invalidate(){generation++;job?.cancel();job=null;pull=null;lift=null;busy=false;pickingPhoto=false;arranging=false;command=null;clearSelection()}
    suspend fun returnPull(success: Boolean,reduced: Boolean,onUse:()->Unit) {
        val frame=pull?:return
        if(frame.returning)return
        frame.returning=true
        val token=generation
        if(!reduced){
            val anim=Animatable(frame.length)
            anim.animateTo(9f,tween(tapeReturnDuration(frame.length-12),easing=CubicBezierEasing(.55f,0f,.2f,1f))){frame.length=value}
            Animatable(0f).animateTo(1f,tween(140,easing=androidx.compose.animation.core.LinearEasing)){frame.length=tapeSettleLength(value)}
        }
        if(token!=generation || pull!==frame)return
        pull=null
        if(success)onUse()
    }
}

/** 실제 렌더링 역순. 확대된 엽서 안의 local 좌표와 측정 크기를 사용한다. */
internal fun tapeHitCandidates(point: Offset,tapes: List<MaskingTapeItem>,sizes: Map<String,IntSize>,postcard: IntSize,density: Float): List<String> =
    tapes.asReversed().filter { t ->
        val size=sizes[t.id]?:maskingTapeSizePx(t,androidx.compose.ui.unit.Density(density))
        val offset=t.offset?:Offset((postcard.width-size.width)/2f,(postcard.height-size.height)/2f)
        val d=point-offset-Offset(size.width/2f,size.height/2f)
        val a=Math.toRadians(-t.rotationDegrees.toDouble());val x=d.x*cos(a)-d.y*sin(a);val y=d.x*sin(a)+d.y*cos(a)
        abs(x)<=max(size.width/2f,24*density) && abs(y)<=max(size.height/2f,24*density)
    }.map {it.id}

internal class TapeHitCycle {
    private var point: Offset?=null;private var ids=emptyList<String>();private var index=0
    fun reset(){point=null;ids=emptyList();index=0}
    fun select(at: Offset,candidates: List<String>,density: Float): String? {
        if(candidates.isEmpty()){reset();return null}
        index=if(point?.let {(it-at).getDistance()<12*density}==true && ids==candidates)(index+1)%candidates.size else 0
        point=at;ids=candidates;return candidates[index]
    }
}
