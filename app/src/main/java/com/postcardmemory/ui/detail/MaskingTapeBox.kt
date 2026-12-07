package com.postcardmemory.ui.detail

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithCache
import com.postcardmemory.ui.theme.InkPrimary

/** A1 정적 상자. 선택/스크롤 위치는 입력값뿐이며 사용·보관·제스처 동작을 노출하지 않는다. */
@Composable
internal fun MaskingTapeBox(
    designs: List<TapeRollDesign>,
    title: String,
    personal: Boolean,
    modifier: Modifier = Modifier,
    selectedIndex: Int? = null,
    scrollDp: Float = 0f,
    paper: Bitmap? = null,
    omittedIndex: Int? = null,
    liftedIndex: Int? = null,
    liftX: () -> Float = { 0f },
    liftProgress: () -> Float = { 0f },
    offsetOf: (Int) -> Float = { 0f }
) {
    val density = LocalDensity.current
    val ink = InkPrimary.toArgb()
    val description = remember(designs, title) {
        "$title, ${designs.size}개. " + designs.joinToString { it.name }
    }
    BoxWithConstraints(modifier.fillMaxWidth().height(TapeBoxGeometry.HEIGHT.dp).semantics {contentDescription=description}) {
        val width=maxWidth.value
        val pool=remember(density.density){HashMap<TapeRollDesign,Pair<Bitmap,Bitmap>>()}
        val cache=remember(width,density.density,density.fontScale,designs,title,personal,paper,ink){
            TapeBoxRenderCache(width,density.density,designs,title,personal,density.fontScale,paper,ink,pool)
        }
        Canvas(Modifier.fillMaxWidth().height(96.dp)){
            val c=drawContext.canvas.nativeCanvas
            cache.draw(c,scrollDp,selectedIndex,omittedIndex,liftedIndex,offsetOf)
            liftedIndex?.let {cache.drawLifted(c,it,liftX(),liftProgress())}
        }
    }
}
