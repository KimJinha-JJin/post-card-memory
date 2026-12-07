package com.postcardmemory.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.*

/** 한 상자에서 시작된 입력을 소유한다. 가로 잔여 delta/fling을 Pager로 dispatch하지 않는다. */
@Composable
internal fun InteractiveTapeBox(
    box: Int,designs: List<TapeRollDesign>,keys: List<String>,state: TapeWorkspaceInteraction,
    enabled: Boolean,paper: android.graphics.Bitmap?,onUse:(Int)->Unit,
    onReorder:(String,Int)->Unit = {_,_->},
    /** null이면 길게 눌러 띄우기 없음(기본 프리셋). true를 돌려줘야 띄운다(저장 중·읽기 전용이면 false). */
    onLiftStart:((String)->Boolean)? = null,
    /** 손을 뗐으면 true(즉시 저장), 다중 터치·취소면 false(원래 순서). */
    onLiftEnd:(Boolean)->Unit = {}
) {
    val density=LocalDensity.current.density
    var width by remember {mutableFloatStateOf(1f)}
    var origin by remember {mutableStateOf(Offset.Zero)}
    var scroll by remember {mutableFloatStateOf(0f)}
    val scope=rememberCoroutineScope()
    var fling by remember {mutableStateOf<Job?>(null)}
    val latestUse by rememberUpdatedState(onUse)
    val latestReorder by rememberUpdatedState(onReorder)
    val latestDesigns by rememberUpdatedState(designs)
    val latestKeys by rememberUpdatedState(keys)
    val reduced=rememberEditorToolbarReducedMotion()
    val haptic=LocalHapticFeedback.current
    val latestLiftStart by rememberUpdatedState(onLiftStart)
    val latestLiftEnd by rememberUpdatedState(onLiftEnd)
    // 롤마다 '칸 위치(dp)'를 하나의 Animatable로 둔다. 순서가 바뀌면 새 칸으로 이어서 미끄러진다.
    // 애니메이션은 화면 scope에서 돌려 순서가 연달아 바뀌어도 중간에 멈춰 겹치지 않고,
    // 감쇠 1의 spring이라 방향이 바뀌어도 속도를 이어받아 튕기지 않는다.
    val slide=remember {mutableStateMapOf<String,Animatable<Float,AnimationVector1D>>()}
    val slideSpec=remember {spring<Float>(dampingRatio=1f,stiffness=600f)}
    LaunchedEffect(keys,reduced){
        keys.forEachIndexed {i,k->
            val target=i*TapeBoxGeometry.SLOT
            val a=slide[k]
            if(a==null)slide[k]=Animatable(target)
            else if(a.targetValue!=target)scope.launch {if(reduced)a.snapTo(target) else a.animateTo(target,slideSpec)}
        }
        val live=keys.toSet();slide.keys.filter {it !in live}.forEach {slide.remove(it)}
    }
    val maxScroll=TapeBoxGeometry.maxScroll(designs.size,width)
    LaunchedEffect(maxScroll){scroll=scroll.coerceIn(0f,maxScroll)}
    LaunchedEffect(enabled,state.arranging){fling?.cancel()}
    fun select(i:Int){state.selectedBox=box;state.selectedKey=keys.getOrNull(i)}
    fun use(i:Int){if(enabled && !state.locked && !state.arranging)latestUse(i)}
    Box(Modifier.fillMaxWidth().height(96.dp).onGloballyPositioned {width=it.size.width/density;origin=it.positionInRoot()}
        .semantics {
            isTraversalGroup=true
            horizontalScrollAxisRange=ScrollAxisRange({scroll},{maxScroll})
            scrollBy {x,_->if(enabled && !state.locked){scroll=(scroll+x/density).coerceIn(0f,maxScroll);true}else false}
            customActions=listOf(CustomAccessibilityAction("다음 테이프 선택"){
                if(enabled && !state.locked && designs.isNotEmpty()){
                    val i=(keys.indexOf(state.selectedKey)+1).coerceIn(0,designs.lastIndex)
                    scroll=(i*58f).coerceIn(0f,maxScroll);select(i);true
                }else false
            })
        }
        .pointerInput(box,enabled,state.arranging) {
            if(!enabled)return@pointerInput
            awaitEachGesture {
                val down=awaitFirstDown(requireUnconsumed=false)
                fling?.cancel()
                val activeDesigns=latestDesigns
                val startScroll=scroll
                fun hit(x:Float,y:Float):Int? = activeDesigns.indices.firstOrNull {i->
                    val rx=TapeBoxGeometry.rollX(i,startScroll)
                    y in 8f..84f && x in (rx-11.8f)..(rx+45.8f) && rx+24f in 10f..(width-10f)
                }
                val index=hit(down.position.x/density,down.position.y/density)
                val dragKey=index?.let {latestKeys.getOrNull(it)}
                val liftStart=latestLiftStart
                val liftKey=if(liftStart!=null && !state.arranging)dragKey else null
                var lift:TapeLift?=null
                var grab=0f
                var pointerX=down.position.x/density
                var edgeJob:Job?=null
                var mode=TapeGestureDirection.Pending
                var previous=down.position
                var lastTime=down.uptimeMillis
                var velocity=0f
                var cancelled=false
                val slop=viewConfiguration.touchSlop
                down.consume()
                if(state.locked){waitForUpOrCancellation();return@awaitEachGesture}
                try {
                    while(true){
                        // 움직이지 않고 길게 누르고 있으면(방향 판정 전) 떠오르기. 그 전에 움직이면 기존 당기기/탐색 그대로.
                        val event=if(mode==TapeGestureDirection.Pending && liftKey!=null){
                            val left=viewConfiguration.longPressTimeoutMillis-(SystemClock.uptimeMillis()-down.uptimeMillis)
                            if(left<=0)null else withTimeoutOrNull(left){awaitPointerEvent(PointerEventPass.Initial)}
                        } else awaitPointerEvent(PointerEventPass.Initial)
                        if(event==null){
                            val i=index!!
                            if(liftStart?.invoke(liftKey!!)==true){
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val rx=TapeBoxGeometry.rollX(i,scroll)
                                grab=pointerX-rx
                                lift=TapeLift(box,liftKey,rx).also {l->state.lift=l
                                    if(reduced)l.progress=1f else scope.launch {Animatable(0f).animateTo(1f,tween(160,easing=FastOutSlowInEasing)){l.progress=value}}}
                                mode=TapeGestureDirection.Lifted
                            } else mode=TapeGestureDirection.Cancelled
                            continue
                        }
                        if(event.changes.count {it.pressed}>1){cancelled=true;event.changes.forEach {it.consume()};break}
                        val p=event.changes.firstOrNull {it.id==down.id}
                        if(p==null){cancelled=true;break}
                        if(p.isConsumed){cancelled=true;break}
                        if(!p.pressed){p.consume();break}
                        val total=p.position-down.position
                        if(mode==TapeGestureDirection.Lifted){
                            val l=lift!!
                            p.consume()
                            pointerX=p.position.x/density
                            l.x=(pointerX-grab).coerceIn(TapeBoxGeometry.WALL,width-TapeBoxGeometry.WALL-TapeBoxGeometry.WIDTH)
                            latestReorder(l.key,tapeLiftTargetIndex(l.x,scroll,latestKeys.size,latestKeys.indexOf(l.key)))
                            if(edgeJob==null)edgeJob=scope.launch {
                                while(true){delay(16)
                                    val direction=when{pointerX<36->-6f;pointerX>width-36->6f;else->0f}
                                    if(direction!=0f){scroll=(scroll+direction).coerceIn(0f,TapeBoxGeometry.maxScroll(latestDesigns.size,width))
                                        latestReorder(l.key,tapeLiftTargetIndex(l.x,scroll,latestKeys.size,latestKeys.indexOf(l.key)))}
                                }
                            }
                            previous=p.position;lastTime=p.uptimeMillis
                            continue
                        }
                        if(mode==TapeGestureDirection.Cancelled){p.consume();previous=p.position;continue}
                        if(mode==TapeGestureDirection.Pending){mode=tapeDirection(total,slop,index!=null)
                            if(mode==TapeGestureDirection.Pull){
                                if(state.arranging){mode=TapeGestureDirection.Horizontal}
                                else {state.clearSelection();state.pull=TapePullFrame(box,index!!,activeDesigns[index],origin,TapeBoxGeometry.rollX(index,scroll))}
                            }
                        }
                        if(state.arranging && index!=null && mode==TapeGestureDirection.Horizontal){
                            p.consume()
                            pointerX=p.position.x/density
                            val at=((p.position.x/density+scroll-29.8f)/58f).roundToInt().coerceIn(0,max(0,activeDesigns.lastIndex))
                            if(dragKey!=null)latestReorder(dragKey,at)
                            val edge=p.position.x/density
                            scroll=(scroll+when {edge<36->-6f;edge>width-36->6f;else->0f}).coerceIn(0f,TapeBoxGeometry.maxScroll(activeDesigns.size,width))
                            if(edgeJob==null)edgeJob=scope.launch {
                                while(true){delay(16)
                                    val direction=when{pointerX<36->-6f;pointerX>width-36->6f;else->0f}
                                    if(direction!=0f){scroll=(scroll+direction).coerceIn(0f,TapeBoxGeometry.maxScroll(latestDesigns.size,width))
                                        val target=((pointerX+scroll-29.8f)/58f).roundToInt().coerceIn(0,max(0,latestKeys.lastIndex))
                                        if(dragKey!=null)latestReorder(dragKey,target)
                                    }
                                }
                            }
                        } else if(mode==TapeGestureDirection.Horizontal){
                            p.consume();scroll=(startScroll-total.x/density).coerceIn(0f,TapeBoxGeometry.maxScroll(activeDesigns.size,width))
                            val dt=(p.uptimeMillis-lastTime).coerceAtLeast(1);velocity=-(p.position.x-previous.x)/density/dt
                        } else if(mode==TapeGestureDirection.Pull){
                            p.consume();state.pull?.length=12f+max(0f,(total.y-slop)/density)
                        }
                        previous=p.position;lastTime=p.uptimeMillis
                    }
                } catch(e:CancellationException){cancelled=true;throw e} finally {
                    edgeJob?.cancel()
                    lift?.let {l->
                        // 띄운 롤은 지금 칸으로 내려앉는다. 취소로 원래 순서가 돌아오면 위 미끄럼이 그만큼 더 옮긴다.
                        val a=slide[l.key]
                        val visual=l.x+scroll-TapeBoxGeometry.rollX(0,0f)
                        if(state.lift===l)state.lift=null
                        latestLiftEnd(!cancelled)
                        // 지금 보이는 자리에서 칸(취소면 원래 칸)으로 내려앉는다. 순서 복귀 애니메이션이 오면 그 값에서 이어간다.
                        if(a!=null)scope.launch {
                            if(reduced){a.snapTo(latestKeys.indexOf(l.key).coerceAtLeast(0)*TapeBoxGeometry.SLOT)}
                            else {a.snapTo(visual);a.animateTo(latestKeys.indexOf(l.key).coerceAtLeast(0)*TapeBoxGeometry.SLOT,slideSpec)}
                        }
                    }
                    val frame=state.pull
                    if(frame!=null && frame.box==box && !frame.returning){
                        val success=tapePullShouldUse(frame.length-12,cancelled)
                        state.job=scope.launch {state.returnPull(success,reduced){index?.let {latestUse(it)}}}
                    } else if(!cancelled && mode==TapeGestureDirection.Pending && index!=null){select(index)}
                    else if(!cancelled && mode==TapeGestureDirection.Horizontal && !state.arranging){
                        fling=scope.launch {var v=velocity;while(abs(v)>.02f){val old=scroll;scroll=(scroll+v*16).coerceIn(0f,TapeBoxGeometry.maxScroll(latestDesigns.size,width));if(old==scroll)break;v*=exp(-16f/325);delay(16)}}
                    }
                }
            }
        }) {
        MaskingTapeBox(designs,if(box==0)"기본 프리셋" else "나만의 테이프",box==1,
            selectedIndex=if(state.selectedBox==box)keys.indexOf(state.selectedKey).takeIf {it>=0} else null,
            scrollDp=scroll,paper=paper,omittedIndex=state.pull?.takeIf {it.box==box}?.index,
            liftedIndex=state.lift?.takeIf {it.box==box}?.let {keys.indexOf(it.key).takeIf {i->i>=0}},
            liftX={state.lift?.x?:0f},liftProgress={state.lift?.progress?:0f},
            offsetOf={i->keys.getOrNull(i)?.let {k->slide[k]?.let {it.value-i*TapeBoxGeometry.SLOT}}?:0f})
        // 실제 그림 폭과 독립된 접근성 선택/사용 대상. 초점을 받은 롤은 상자 안으로 가져온다.
        designs.forEachIndexed {i,d->
            Box(Modifier.offset(x=(TapeBoxGeometry.rollX(i,scroll)-8).dp).width(50.dp).height(80.dp)
                .semantics {
                    contentDescription="${d.name}, ${i+1}/${designs.size}"
                    onClick("선택") {if(enabled && !state.locked){scroll=(i*58f).coerceIn(0f,maxScroll);select(i);true}else false}
                    customActions=if(state.arranging)listOf(
                        CustomAccessibilityAction("앞으로 이동"){if(enabled && !state.locked && i>0)latestReorder(keys[i],i-1);true},
                        CustomAccessibilityAction("뒤로 이동"){if(enabled && !state.locked && i<designs.lastIndex)latestReorder(keys[i],i+1);true})
                    else listOf(CustomAccessibilityAction("이 테이프 쓰기"){use(i);true})
                })
        }
    }
}

/** 패널 clip 바깥, 도크 위, 시스템 내비 영역 안쪽의 비입력 당김층. */
@Composable
internal fun TapePullOverlay(state:TapeWorkspaceInteraction,rootOrigin:Offset,modifier:Modifier=Modifier) {
    val frame=state.pull?:return
    val density=LocalDensity.current.density
    val drawing=remember(frame,density){MaskingTapeBoxDrawing(100f,density,listOf(frame.design),"",false)}
    val roll=remember(frame,density){drawing.surface(frame.design,true)}
    val strip=remember(frame,density){drawing.surface(frame.design,false)}
    DisposableEffect(roll,strip){onDispose{roll.recycle();strip.recycle()}}
    Canvas(modifier.fillMaxSize()){
        val c=drawContext.canvas.nativeCanvas
        c.save();c.clipRect(0f,0f,size.width,size.height);c.translate(frame.origin.x-rootOrigin.x,frame.origin.y-rootOrigin.y);c.scale(density,density)
        c.save();c.clipRect(frame.rollX-8f,0f,frame.rollX+45f,54f)
        drawing.drawRoll(c,frame.design,roll,frame.rollX,frame.length);c.restore()
        drawing.drawTail(c,strip,frame.rollX,frame.length)
        if(!frame.returning){
            val reached=frame.length-12>=TAPE_PULL_THRESHOLD_DP
            val x=frame.rollX+7.8f*cos(TapeBoxGeometry.lipAngle)+38
            val y=66+TAPE_PULL_THRESHOLD_DP
            c.drawRect(x,y-.75f,x+(if(reached)10 else 7),y+.75f,android.graphics.Paint().apply {color=if(reached)0xFF8C5F00.toInt() else 0x611A1324})
        }
        c.restore()
    }
}
