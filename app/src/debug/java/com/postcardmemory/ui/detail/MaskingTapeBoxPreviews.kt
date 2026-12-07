package com.postcardmemory.ui.detail

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.postcardmemory.R
import com.postcardmemory.ui.theme.PaperCanvas
import com.postcardmemory.ui.theme.PaperSurface

/** debug Preview에만 있는 견본. 실제 엽서/저장소/Activity 진입점과 연결하지 않는다. */
@Composable
internal fun MaskingTapeBoxStudy(
    empty: Boolean = false,
    full: Boolean = false,
    buttons: Boolean = false,
    panelScroll: ScrollState = rememberScrollState(),
    onBounds: (String, Rect) -> Unit = { _, _ -> }
) {
    val resources = LocalContext.current.resources
    val paper = remember(resources) { BitmapFactory.decodeResource(resources, R.drawable.gallery_paper_tile) }
    val presets = remember { presetMaskingTapeStyles.map { TapeRollDesign.from(MaskingTapeItem(style = it)) } }
    val mine = remember(empty, full) {
        if(empty) emptyList() else List(if(full) 10 else 4) { i ->
            TapeRollDesign.from(MaskingTapeItem(style=MaskingTapeStyle.CUSTOM,
                customBaseColorArgb=0xFFF6D9CF, customPatternColorArgb=0xFFD0674F,
                customPatternKind=MaskingTapePatternKind.entries[i%6]), "우리집 고양이 ${i+1}") }
    }
    val density = LocalDensity.current
    var dockPx by remember { mutableIntStateOf(0) }
    MaterialTheme {
        Box(Modifier.fillMaxSize().background(PaperCanvas)) {
            Column {
                Spacer(Modifier.height(24.dp))
                Box(Modifier.fillMaxWidth().height(57.dp),contentAlignment=Alignment.Center) { Text("정적 검토 · 사용자 엽서 연결 없음") }
                EditorTopTabBar(4,listOf("사진","배경","글귀","스티커","테이프","도장","낙서"),false,{})
                BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=7.dp),contentAlignment=Alignment.Center) {
                    // 목업의 엽서 자리만 표시. 실제 DetailScreen/사용자 엽서를 대체하지 않는다.
                    Box(Modifier.size(maxWidth*.8f).background(PaperSurface).onGloballyPositioned {onBounds("card",it.boundsInRoot())},contentAlignment=Alignment.Center) { Text("엽서 영역 견본") }
                }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(panelScroll),horizontalAlignment=Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(14.dp))
                    MaskingTapeBox(presets,"기본 프리셋",false,Modifier.fillMaxWidth(.92f).onGloballyPositioned {onBounds("presets",it.boundsInRoot())},paper=paper)
                    Spacer(Modifier.height(10.dp))
                    MaskingTapeBox(mine,"나만의 테이프",true,Modifier.fillMaxWidth(.92f).onGloballyPositioned {onBounds("mine",it.boundsInRoot())},selectedIndex=if(empty)null else 0,paper=paper)
                    // 후속 사용 공간 + 실측 도크 여백. 원래 화면의 Spacer를 추가/변경하지 않는다.
                    Spacer(Modifier.height(80.dp + with(density) { dockPx.toDp() }))
                }
            }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(PaperCanvas)
                .onSizeChanged { dockPx=it.height }.onGloballyPositioned {onBounds("dock",it.boundsInRoot())},horizontalAlignment=Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().heightIn(min=48.dp).padding(8.dp),contentAlignment=Alignment.Center) { Text("A1 정적 견본 · 사용 기능은 기존 화면 유지") }
                Spacer(Modifier.height(if(buttons)48.dp else 24.dp))
            }
        }
    }
}

@Preview(name="360×740 · 3버튼 · 빈 상자",widthDp=360,heightDp=740,showBackground=true)
@Composable private fun TapeBoxSmallPreview() = MaskingTapeBoxStudy(empty=true,buttons=true)
@Preview(name="390×844 · 이름표",widthDp=390,heightDp=844,showBackground=true)
@Composable private fun TapeBoxRegularPreview() = MaskingTapeBoxStudy()
@Preview(name="360×740 · 제스처",widthDp=360,heightDp=740,showBackground=true)
@Composable private fun TapeBoxSmallGesturePreview() = MaskingTapeBoxStudy()
@Preview(name="390×844 · 3버튼",widthDp=390,heightDp=844,showBackground=true)
@Composable private fun TapeBoxRegularButtonsPreview() = MaskingTapeBoxStudy(buttons=true)
@Preview(name="412×915 · 가득 찬 상자",widthDp=412,heightDp=915,showBackground=true)
@Composable private fun TapeBoxFullPreview() = MaskingTapeBoxStudy(full=true)
@Preview(name="412×915 · 3버튼",widthDp=412,heightDp=915,showBackground=true)
@Composable private fun TapeBoxFullButtonsPreview() = MaskingTapeBoxStudy(full=true,buttons=true)
@Preview(name="360×740 · 큰 글꼴 200%",widthDp=360,heightDp=740,fontScale=2f,showBackground=true)
@Composable private fun TapeBoxLargeFontPreview() = MaskingTapeBoxStudy(full=true,buttons=true)
