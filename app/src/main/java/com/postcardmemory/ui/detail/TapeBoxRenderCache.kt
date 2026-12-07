package com.postcardmemory.ui.detail

import android.graphics.Bitmap
import android.graphics.Canvas
import kotlin.math.roundToInt

/** 가로 이동 때도 비트맵을 만들지 않는다. 외형/디자인/크기 변경 때만 정적 층을 준비한다. */
internal class TapeBoxRenderCache(val width:Float,val density:Float,private val designs:List<TapeRollDesign>,title:String,personal:Boolean,fontScale:Float,paper:Bitmap?,ink:Int,
    /** 같은 밀도의 롤 이미지 재사용 풀(재정렬·이름 변경 때 남은 롤을 다시 만들지 않는다). 해제는 GC에 맡긴다. */
    pool:MutableMap<TapeRollDesign,Pair<Bitmap,Bitmap>> = HashMap()) {
    private val drawing=MaskingTapeBoxDrawing(width,density,designs,title,personal,fontScale=fontScale,paper=paper,inkArgb=ink,omitAll=true,skipWalls=true)
    private val plate=drawing.bitmap
    private val images=designs.map {d->
        pool.getOrPut(d){
            val wound=drawing.surface(d,true);val loose=drawing.surface(d,false)
            fun image(draw:(Canvas)->Unit)=Bitmap.createBitmap((60*density).roundToInt(),(96*density).roundToInt(),Bitmap.Config.ARGB_8888).also {b->Canvas(b).also {it.scale(density,density);draw(it)}}
            val pair=image {drawing.drawRoll(it,d,wound,9.8f)} to image {drawing.drawTail(it,loose,9.8f)}
            wound.recycle();loose.recycle();pair
        }
    }.also {pool.keys.retainAll(designs.toSet())}
    /**
     * [offsetOf]는 재정렬 때 비켜주는 롤의 남은 미끄럼(dp), [lifted]는 띄운 롤(칸에서는 빼고 [drawLifted]가 맨 위에 그림).
     * 비트맵은 만들지 않고 이미 준비된 롤 이미지만 옮겨 그린다.
     */
    fun draw(c:Canvas,scroll:Float,selected:Int?,omitted:Int?,lifted:Int?=null,offsetOf:(Int)->Float={0f}){
        c.drawBitmap(plate,0f,0f,null)
        fun x(i:Int)=TapeBoxGeometry.rollX(i,scroll)+offsetOf(i)
        val visible=designs.indices.filter {val rx=x(it);it!=omitted && it!=lifted && rx+41.8f>=10 && rx-7.8f<=width-10}
        c.save();c.clipRect(10*density,0f,(width-10)*density,54*density)
        visible.forEach {i->c.drawBitmap(images[i].first,(x(i)-9.8f)*density,0f,null)};c.restore()
        c.save();c.clipRect(10*density,0f,(width-10)*density,96*density)
        visible.forEach {i->c.drawBitmap(images[i].second,(x(i)-9.8f)*density,0f,null)};c.restore()
        c.save();c.scale(density,density);drawing.drawWalls(c)
        selected?.takeIf {it in visible}?.let {drawing.drawName(c,designs[it].name,x(it))};c.restore()
    }

    /** 길게 눌러 띄운 롤: 상자 바닥 그림자 + 롤 전체(앞판 위로)를 살짝 들고 키워 맨 위에 그린다. */
    fun drawLifted(c:Canvas,i:Int,xDp:Float,progress:Float){
        val img=images.getOrNull(i)?:return
        val p=progress.coerceIn(0f,1f)
        c.save();c.scale(density,density)
        val shadow=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {color=0x01000000;setShadowLayer(3f+3f*p,0f,1.5f+2.5f*p,android.graphics.Color.argb((0x38+0x20*p).roundToInt(),0x3A,0x28,0x14))}
        c.drawOval(android.graphics.RectF(xDp-4f,58f,xDp+40f,66f),shadow)
        c.restore()
        c.save()
        val s=1f+.06f*p
        c.translate(0f,-6f*density*p);c.scale(s,s,(xDp+17f)*density,40f*density)
        c.drawBitmap(img.first,(xDp-9.8f)*density,0f,null);c.drawBitmap(img.second,(xDp-9.8f)*density,0f,null)
        c.restore()
    }
}
