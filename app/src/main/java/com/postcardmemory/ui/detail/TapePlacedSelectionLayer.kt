package com.postcardmemory.ui.detail

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize

/**
 * 다른 꾸미기에 가려진 테이프도 같은 엽서 local 좌표에서 고른다.
 * 이 층이 붙인 테이프 위의 입력을 모두 받으므로, 131일차 들림 손맛([liftFor])도 여기서
 * 기존과 같은 시점(닿음→들림, 이동→기울기, 뗌/취소→내려앉음)으로 전달한다.
 */
@Composable
internal fun TapePlacedSelectionLayer(
    tapes:List<MaskingTapeItem>,sizes:Map<String,IntSize>,postcardSize:IntSize,selectedId:String?,
    onSelect:(String?)->Unit,onDragStart:()->Unit,onMove:(String,Offset)->Unit,
    liftFor:(String)->DecorationLiftState? = {null}
) {
    val currentTapes by rememberUpdatedState(tapes)
    val currentSizes by rememberUpdatedState(sizes)
    val selected by rememberUpdatedState(selectedId)
    val select by rememberUpdatedState(onSelect)
    val move by rememberUpdatedState(onMove)
    val startDrag by rememberUpdatedState(onDragStart)
    val lift by rememberUpdatedState(liftFor)
    val density=LocalDensity.current.density
    val cycle=remember {TapeHitCycle()}
    LaunchedEffect(tapes,postcardSize){cycle.reset()}
    Box(Modifier.fillMaxSize().pointerInput(postcardSize,density){
        awaitEachGesture {
            val down=awaitFirstDown(requireUnconsumed=false)
            val hits=tapeHitCandidates(down.position,currentTapes,currentSizes,postcardSize,density)
            val dragId=selected?.takeIf {it in hits}?:hits.firstOrNull()
            val liftState=dragId?.let(lift)
            liftState?.onPress()
            var last=down.position;var dragging=false;var cancelled=false
            try {
                while(true){
                    val event=awaitPointerEvent()
                    val multi=event.changes.count {it.pressed}>1
                    if(multi){cycle.reset();cancelled=true;break}
                    val p=event.changes.firstOrNull {it.id==down.id}
                    if(p==null){cancelled=true;break}
                    if(!p.pressed){
                        if(!dragging && !cancelled){select(cycle.select(p.position,tapeHitCandidates(p.position,currentTapes,currentSizes,postcardSize,density),density));p.consume()}
                        break
                    }
                    if(!dragging && (p.position-down.position).getDistance()>viewConfiguration.touchSlop){
                        cycle.reset()
                        if(dragId==null){cancelled=true;break}
                        dragging=true;startDrag();select(dragId)
                    }
                    if(dragging && dragId!=null){
                        p.consume();move(dragId,p.position-last)
                        liftState?.onDrag((p.position.x-last.x)/density,p.uptimeMillis-p.previousUptimeMillis,false)
                    }
                    last=p.position
                }
            } finally {
                // 손을 떼든 취소되든(다중 터치·제스처 재시작·기능 전환) 항상 내려앉는다.
                liftState?.onRelease()
            }
        }
    })
}
