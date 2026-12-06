package com.postcardmemory.ui.detail

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 실제 공용 직물 painter의 NATIVE Canvas 검사. Compose 전체 화면/기기 GPU 검사는 아니다. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class EditorCanvasRenderTest {
    private fun file(path: String) = listOf(File(path),File("../$path"),File("app/$path")).first { it.exists() }
    private val surface by lazy { BitmapFactory.decodeFile(file("src/main/res/drawable-nodpi/editor_canvas_surface.png").path).asImageBitmap() }
    private val fold by lazy { BitmapFactory.decodeFile(file("src/main/res/drawable-nodpi/editor_canvas_fold_light.png").path).asImageBitmap() }
    private fun render(selected: Boolean, index: Int = 2): Bitmap {
        val bitmap=Bitmap.createBitmap(165,133,Bitmap.Config.ARGB_8888)
        val size=Size(165f,133f)
        val drawing=EditorCanvasDrawing(size,3f,index,selected)
        CanvasDrawScope().draw(Density(3f),LayoutDirection.Ltr,Canvas(bitmap.asImageBitmap()),size) {
            with(drawing) { draw(surface,fold) }
        }
        return bitmap
    }
    private fun pixels(b: Bitmap) = IntArray(b.width*b.height).also { b.getPixels(it,0,b.width,0,0,b.width,b.height) }
    private fun brightness(c: Int) = ((c ushr 16 and 255)+(c ushr 8 and 255)+(c and 255))/3.0

    @Test fun nativePainter_keepsTextileDetailAndDeterministicPixels() {
        println("TOOLBAR_BITMAP surfaceBytes=${surface.asAndroidBitmap().allocationByteCount} foldBytes=${fold.asAndroidBitmap().allocationByteCount}")
        val first=render(true)
        assertArrayEquals(pixels(first),pixels(render(true)))
        assertTrue("표면은 단색/빈 이미지가 아님",pixels(first).distinct().size>100)
        assertEquals(255,first.getPixel(80,60) ushr 24)
        // 비교 증거는 실제 재질 painter만 그린 샘플이며 앱 화면 캡처가 아니다.
        val out=Bitmap.createBitmap(346,153,Bitmap.Config.ARGB_8888)
        val canvas=android.graphics.Canvas(out);out.eraseColor(0xFFF4ECDE.toInt())
        canvas.drawBitmap(first,5f,5f,null);canvas.drawBitmap(render(false),176f,5f,null)
        // 연구 폴더(미추적·보호 자료)를 덮어쓰지 않도록 빌드 산출물 폴더에만 남긴다.
        val destination=File(if (File("src/main").exists()) "build" else "app/build","reports/editor-canvas").apply { mkdirs() }.resolve("android-native-labels.png")
        destination.outputStream().use { out.compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    @Test fun nativePainter_shadesUnselectedWithoutLosingOpaqueSurfaceAndRestoresOriginal() {
        val on=render(true);val off=render(false)
        val values=(20 until 100).flatMap { y -> (20 until 145).map { x -> brightness(on.getPixel(x,y))-brightness(off.getPixel(x,y)) } }
        assertTrue("선택은 비선택보다 밝음",values.average() in 10.0..22.0)
        assertEquals(255,off.getPixel(80,60) ushr 24)
        assertArrayEquals("다른 선택을 그린 뒤에도 원래 표면 유지",pixels(on),pixels(render(true)))
        assertFalse("탭마다 고정된 다른 영역",pixels(on).contentEquals(pixels(render(true,3))))
    }
    @Test fun largeFont_nativeAdvanceReportsOneLineConstraintWithoutFontScaleCap() {
        val paint=Paint().apply { typeface=Typeface.create("sans-serif",Typeface.BOLD) }
        var largeOverflow=false
        for(width in listOf(320,360,390,412)) for(scale in listOf(1f,1.5f,2f)) {
            paint.textSize=11f*scale*3f
            val available=(width/7f-1f)*3f
            val clipped=listOf("사진","배경","글귀","스티커","테이프","도장","낙서").filter { paint.measureText(it)>available }
            if(scale==2f&&clipped.isNotEmpty())largeOverflow=true
            println("TOOLBAR_FONT widthDp=$width scale=$scale oneLineOverflow=$clipped")
        }
        assertTrue("200%에서 한 줄의 물리적 제약을 숨기지 않음",largeOverflow)
    }
    /**
     * 평균색이 아니라 실제 글자가 놓이는 띠(라벨 아래 10dp 여백 위 16dp, 가운데 70%)의
     * 렌더 픽셀마다 잉크를 합성해 대비를 구한다. 결의 어두운 실 위 글자까지 보도록
     * 7개 탭 crop 전체에서 하위 5% 대비가 4.5:1 이상이어야 한다(밀도 3, 390dp 폭 기준).
     */
    @Test fun inkContrast_meetsSmallTextTargetAgainstRenderedGlyphBandOnEveryTab() {
        fun linear(v: Int): Double { val s=v/255.0;return if(s<=.04045)s/12.92 else Math.pow((s+.055)/1.055,2.4) }
        fun luminance(r: Int,g: Int,b: Int)=.2126*linear(r)+.7152*linear(g)+.0722*linear(b)
        for(selected in listOf(false,true)) {
            val ink=editorCanvasInkArgb(selected);val alpha=(ink ushr 24)/255.0
            val ratios=ArrayList<Double>()
            for(index in 0..6) {
                val b=render(selected,index)
                val bottom=b.height-30;val top=bottom-48
                for(y in top until bottom)for(x in (b.width*.15).toInt() until (b.width*.85).toInt()) {
                    val c=b.getPixel(x,y)
                    val bg=intArrayOf(c ushr 16 and 255,c ushr 8 and 255,c and 255)
                    val mix=IntArray(3) { ch -> Math.round((ink ushr (16-ch*8) and 255)*alpha+bg[ch]*(1-alpha)).toInt() }
                    ratios+=(luminance(bg[0],bg[1],bg[2])+.05)/(luminance(mix[0],mix[1],mix[2])+.05)
                }
            }
            ratios.sort()
            val p05=ratios[ratios.size/20];val median=ratios[ratios.size/2]
            println("TOOLBAR_CONTRAST selected=$selected min=${ratios.first()} p05=$p05 median=$median")
            assertTrue("글자 띠 하위5% 대비 $p05",p05>=4.5)
        }
    }
}
