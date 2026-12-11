package com.postcardmemory.ui.detail

import android.app.Application
import android.graphics.*
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.postcardmemory.utils.PostcardImageExporter
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.roundToInt

/** 실제 A1 Android painter의 software NATIVE 결과. Compose 전체 화면/기기 GPU/제스처 검사는 아니다. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[34],manifest=Config.NONE,application=Application::class)
class MaskingTapeBoxDrawingTest {
    private val presets get()=presetMaskingTapeStyles.map { TapeRollDesign.from(MaskingTapeItem(style=it)) }
    private fun source(path:String)=listOf(File(path),File("../$path"),File("app/$path")).first {it.isFile}
    private val paper by lazy {BitmapFactory.decodeFile(source("src/main/res/drawable-nodpi/gallery_paper_tile.png").path)}
    private val output get()=File(if(File("src/main").exists())"build" else "app/build","reports/masking-tape-a1").apply {mkdirs()}
    private fun pixels(b:Bitmap)=IntArray(b.width*b.height).also {b.getPixels(it,0,b.width,0,0,b.width,b.height)}
    private fun box(rolls:List<TapeRollDesign> = presets,width:Float=358.8f,selected:Int?=null,scroll:Float=0f,font:Float=1f)=
        MaskingTapeBoxDrawing(width,2f,rolls,"나만의 테이프",true,selected,scroll,font,paper).bitmap
    private fun save(b:Bitmap,name:String){File(output,name).outputStream().use { b.compress(Bitmap.CompressFormat.PNG,100,it) }}

    @Test fun reorderReusesRollImagesAndDropsRemovedDesigns() {
        val pool=HashMap<TapeRollDesign,Pair<Bitmap,Bitmap>>()
        val first=presets.take(3)
        TapeBoxRenderCache(358.8f,2f,first,"나만의 테이프",true,1f,paper,0xFF1A1324.toInt(),pool)
        val before=first.associateWith {pool.getValue(it)}
        val reordered=first.reversed()
        val cache=TapeBoxRenderCache(358.8f,2f,reordered,"나만의 테이프",true,1f,paper,0xFF1A1324.toInt(),pool)
        first.forEach {assertSame("순서만 바뀐 롤은 이미지를 다시 만들지 않음",before.getValue(it),pool.getValue(it))}
        TapeBoxRenderCache(358.8f,2f,reordered.take(2),"나만의 테이프",true,1f,paper,0xFF1A1324.toInt(),pool)
        assertEquals(reordered.take(2).toSet(),pool.keys)
        // 순서가 바뀐 캐시와 새로 만든 캐시의 화면 결과가 같아야 한다(재사용이 그림을 바꾸지 않음).
        fun render(c:TapeBoxRenderCache)=Bitmap.createBitmap((358.8f*2).roundToInt(),192,Bitmap.Config.ARGB_8888).also {c.draw(Canvas(it),0f,null,null)}
        assertArrayEquals(pixels(render(TapeBoxRenderCache(358.8f,2f,reordered,"나만의 테이프",true,1f,paper,0xFF1A1324.toInt()))),pixels(render(cache)))
    }

    @Test fun geometry_preservesApprovedProjectionAndRestJoin() {
        assertEquals(96f,TapeBoxGeometry.HEIGHT)
        assertEquals(54f,TapeBoxGeometry.LIP)
        assertEquals(34f,TapeBoxGeometry.WIDTH)
        assertEquals(26f,TapeBoxGeometry.RADIUS)
        assertEquals(TapeBoxGeometry.rollU(12f,TapeBoxGeometry.lipAngle),TapeBoxGeometry.stripU(12f,54f),.00001f)
        assertEquals(595.6f-(358.8f-20),TapeBoxGeometry.maxScroll(10,358.8f),.001f)
    }

    @Test fun allSevenPresets_surviveDynamicDesignMappingWithoutPlacementState() {
        assertEquals(7,presets.size)
        presetMaskingTapeStyles.zip(presets).forEach { (style,d) ->
            assertEquals(style.label,d.name);assertEquals(style.baseColorArgb,d.base)
            assertEquals(style.patternColorArgb,d.pattern);assertEquals(style.patternKind,d.kind)
            assertEquals(style.alpha,d.alpha,0f)
        }
        val surfaces=presets.map {d->pixels(MaskingTapeBoxDrawing(360f,2f,listOf(d),"기본",false).surface(d,false)).contentHashCode()}
        assertEquals("기존 7종이 서로 다른 표면",7,surfaces.toSet().size)
    }

    /**
     * 159일차: 사선은 저장 이미지와 픽셀까지 같다. 격자·도트·별·하트는 롤의 길이 방향 시작점만 이음매 때문에
     * 다르므로, 저장 이미지의 가로 시작점을 롤과 같게 맞춘 길이(가운데 = 롤의 무늬 자리)에서 폭 방향까지 픽셀로 비교한다.
     */
    @Test fun fivePatterns_matchExistingJpgRendererPixels() {
        val method=PostcardImageExporter::class.java.getDeclaredMethod("drawMaskingTapePatternOverlay",Canvas::class.java,RectF::class.java,
            java.lang.Long.TYPE,MaskingTapePatternKind::class.java).apply {isAccessible=true}
        val h=100f;val pitch=h*MASKING_TAPE_PATTERN_PITCH_RATIO
        // 가운데가 pitch/2 + 3*pitch 인 폭 = 7*pitch = 294px(정수).
        val w=7*pitch
        for(kind in MaskingTapePatternKind.entries.filter {it!=MaskingTapePatternKind.PLAIN}) {
            val design=presets[0].copy(kind=kind)
            val actual=Bitmap.createBitmap(w.roundToInt(),h.toInt(),Bitmap.Config.ARGB_8888)
            val expected=Bitmap.createBitmap(w.roundToInt(),h.toInt(),Bitmap.Config.ARGB_8888)
            MaskingTapeBoxDrawing(360f,1f,listOf(design),"",false).drawPattern(Canvas(actual),design,w,h)
            method.invoke(PostcardImageExporter,Canvas(expected),RectF(0f,0f,w,h),design.pattern,kind)
            // 양 끝 한 칸은 잘리는 기준(길이 방향)이 서로 달라 뺀다.
            val edge=(pitch).roundToInt();val inner=w.roundToInt()-2*edge
            fun mid(b:Bitmap)=IntArray(inner*b.height).also {b.getPixels(it,0,inner,edge,0,inner,b.height)}
            val a=mid(actual);val e=mid(expected)
            assertTrue("무늬가 그려져야 함 $kind",a.any {it!=0})
            assertEquals("기존 JPG 무늬 $kind 안티앨리어싱 오차 초과 픽셀",0,a.indices.count {kotlin.math.abs(Color.alpha(a[it])-Color.alpha(e[it]))>2})
        }
    }

    @Test fun material_isDeterministicAndOnlyRollsChangeWhenScrolling() {
        val a=box();val b=box(scroll=58f);assertArrayEquals(pixels(a),pixels(box()))
        assertEquals(a.getPixel(20,180),b.getPixel(20,180))
        assertEquals(a.getPixel(4,50),b.getPixel(4,50))
        assertFalse(pixels(a).contentEquals(pixels(b)))
        // 합판 단면 3겹이 평면 단색 앞판으로 사라지는 회귀를 막는다.
        assertNotEquals(a.getPixel(300,108),a.getPixel(300,111))
        assertNotEquals(a.getPixel(300,111),a.getPixel(300,113))
    }

    @Test fun frontOccludesRollButTornTailIsAboveFrontAndHoleIsVisible() {
        val d=presets.first();val a=box(listOf(d));val empty=box(emptyList())
        assertEquals("꼬리 밖 롤 하단은 앞판에 가려짐",empty.getPixel(60,120),a.getPixel(60,120))
        assertNotEquals("꼬리는 앞판 위",empty.getPixel(100,120),a.getPixel(100,120))
        val hole=a.getPixel(60,76);val rim=a.getPixel(60,50)
        assertTrue("심의 구멍은 테두리보다 어두움",Color.red(hole)<Color.red(rim))
        val path=MaskingTapeBoxDrawing(360f,2f,listOf(d),"",false).tailPath(0f)
        val bounds=RectF();path.computeBounds(bounds,true)
        assertTrue("찢긴 끝이 반듯한 66dp를 넘어감",bounds.bottom>66f)
    }

    @Test fun opaqueWoundSurface_doesNotChangeLooseTapeAlphaOrSourcePhoto() {
        val d=presets.last();val drawing=MaskingTapeBoxDrawing(360f,2f,listOf(d),"",false)
        val wound=drawing.surface(d,true);val loose=drawing.surface(d,false)
        assertEquals(255,Color.alpha(wound.getPixel(10,10)))
        assertTrue(Color.alpha(loose.getPixel(10,10)) in 175..181)
        val photo=Bitmap.createBitmap(40,20,Bitmap.Config.ARGB_8888).apply {eraseColor(Color.BLUE)}
        val before=pixels(photo);box(listOf(d.copy(photo=photo)))
        assertFalse(photo.isRecycled);assertArrayEquals(before,pixels(photo))
    }

    @Test fun emptyFullNameAndScrollEnd_renderAtThreeWidthsAndLargeFont() {
        for(width in listOf(360f,390f,412f))for(font in listOf(1f,2f)) {
            val w=width*.92f
            val full=List(10){i->presets[i%7].copy(name="우리집 고양이의 하루")}
            val board=Bitmap.createBitmap((width*2).toInt(),700,Bitmap.Config.ARGB_8888)
            val c=Canvas(board);c.drawColor(0xFFF4ECDE.toInt())
            val x=(width-w)
            c.drawBitmap(MaskingTapeBoxDrawing(w,2f,presets,"기본 프리셋",false,fontScale=font,paper=paper).bitmap,x,16f,null)
            c.drawBitmap(box(emptyList(),w,font=font),x,220f,null)
            c.drawBitmap(box(full,w,0,font=font),x,424f,null)
            save(board,"native-boxes-${width.toInt()}-font${font.toInt()}.png")
            assertEquals(255,Color.alpha(board.getPixel((width).toInt(),440)))
            val end=box(full,w,9,TapeBoxGeometry.maxScroll(10,w),font)
            save(end,"native-full-end-${width.toInt()}-font${font.toInt()}.png")
            assertEquals((w*2).roundToInt(),end.width)
        }
    }

    @Test fun composeCanvasAdapter_usesSameRasterAtPhysicalDensity() {
        val b=box();val out=Bitmap.createBitmap(b.width,b.height,Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(Density(2f),LayoutDirection.Ltr,androidx.compose.ui.graphics.Canvas(out.asImageBitmap()),Size(b.width.toFloat(),b.height.toFloat())) {
            drawImage(b.asImageBitmap())
        }
        assertArrayEquals(pixels(b),pixels(out));save(out,"native-compose-drawscope-390.png")
    }
    @Test fun pulledStripUsesMaterialCoordinatesWithoutStretching() {
        val d=presets[1];val drawing=MaskingTapeBoxDrawing(360f,2f,listOf(d),"",false)
        val texture=drawing.surface(d,false)
        fun strip(length:Float)=Bitmap.createBitmap(160,500,Bitmap.Config.ARGB_8888).also {b->
            val c=Canvas(b);c.scale(2f,2f);drawing.drawTail(c,texture,10f,length)
        }
        val a=strip(100f);val b=strip(130f)
        for(distance in 20..80 step 3)assertEquals("끝에서 같은 재료 위치 $distance",a.getPixel(60,(54+100-distance)*2),b.getPixel(60,(54+130-distance)*2))
        texture.recycle()
    }
}
