package com.postcardmemory.ui.detail

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.*

/** A1: 표시 전용 디자인 값. 엽서 배치/보관 모델이나 사용자 파일 소유권을 갖지 않는다. */
internal data class TapeRollDesign(
    val name: String,
    val base: Long,
    val pattern: Long,
    val kind: MaskingTapePatternKind,
    val alpha: Float,
    val photo: Bitmap? = null
) {
    companion object {
        fun from(tape: MaskingTapeItem, name: String = tape.style.label, photo: Bitmap? = null) =
            TapeRollDesign(name, tape.effectiveBaseColorArgb(), tape.effectivePatternColorArgb(),
                tape.effectivePatternKind(), tape.style.alpha, photo)
    }
}

/** 목업 B의 논리 좌표. 물리 px가 아니라 dp로 사용한다. */
internal object TapeBoxGeometry {
    const val HEIGHT = 96f
    const val WALL = 10f
    const val SLOT = 58f
    const val WIDTH = 34f
    const val RADIUS = 26f
    const val CENTER_Y = 38f
    const val LIP = 54f
    const val REST = 12f
    const val SIDE = RADIUS * .3f
    val lipAngle = asin((LIP - CENTER_Y) / RADIUS)
    fun rollX(index: Int, scroll: Float) = WALL + 12f + SIDE + index * SLOT - scroll
    fun maxScroll(count: Int, width: Float) =
        max(0f, 24f + SIDE * 2 + count * SLOT - (SLOT - WIDTH) - (width - WALL * 2))
    fun rollU(length: Float, angle: Float) = length + RADIUS * (lipAngle - angle)
    fun stripU(length: Float, y: Float) = LIP + length - y
}

/** Compose와 JVM NATIVE가 같은 Android painter를 사용한다. 기존 부착 renderer는 변경하지 않는다. */
internal class MaskingTapeBoxDrawing(
    val widthDp: Float,
    val density: Float,
    private val rolls: List<TapeRollDesign>,
    private val title: String,
    private val personal: Boolean,
    private val selectedIndex: Int? = null,
    scrollDp: Float = 0f,
    private val fontScale: Float = 1f,
    private val paper: Bitmap? = null,
    private val inkArgb: Int = 0xFF1A1324.toInt(),
    private val omittedIndex: Int? = null,
    private val omitAll: Boolean = false,
    private val skipWalls: Boolean = false
) {
    init { require(widthDp > 40 && density > 0 && fontScale > 0 && rolls.size <= 10) }
    private val scroll = scrollDp.coerceIn(0f, TapeBoxGeometry.maxScroll(rolls.size, widthDp))
    private fun paint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private fun rgb(value: Long, alpha: Float = 1f) =
        (value.toInt() and 0xFFFFFF) or ((alpha.coerceIn(0f, 1f) * 255).roundToInt() shl 24)
    private fun gradient(x0: Float, y0: Float, x1: Float, y1: Float, a: Int, b: Int) =
        Paint().apply { shader = LinearGradient(x0, y0, x1, y1, a, b, Shader.TileMode.CLAMP) }
    private fun rect(c: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) =
        c.drawRect(l, t, r, b, paint(color))
    private fun scaledColor(value: Long, factor: Float): Int = Color.rgb(
        ((value shr 16 and 255) * factor).toInt(), ((value shr 8 and 255) * factor).toInt(),
        ((value and 255) * factor).toInt())

    /** 크기/디자인 변경 때만 생성한다. 그리기 프레임에서 decode나 파일 I/O는 하지 않는다. */
    val bitmap: Bitmap by lazy {
        val b = Bitmap.createBitmap((widthDp * density).roundToInt(),
            (TapeBoxGeometry.HEIGHT * density).roundToInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.scale(density, density)
        drawBack(c)
        c.save(); c.clipRect(10f, 0f, widthDp - 10f, 96f)
        val visible = rolls.indices.filter { val x = TapeBoxGeometry.rollX(it, scroll)
            !omitAll && it != omittedIndex &&
            x + 34f + 7.8f >= 10 && x - 7.8f <= widthDp - 10 }
        // Texture ownership is local to this cached box; temporary strips are released after rasterization.
        val textures = visible.associateWith { surface(rolls[it], true) to surface(rolls[it], false) }
        visible.forEach { i -> drawRoll(c, rolls[i], textures.getValue(i).first, TapeBoxGeometry.rollX(i, scroll)) }
        c.restore()
        drawFront(c)
        c.save(); c.clipRect(10f, 0f, widthDp - 10f, 96f)
        visible.forEach { i -> drawTail(c, textures.getValue(i).second, TapeBoxGeometry.rollX(i, scroll)) }
        c.restore()
        if(!skipWalls)drawWalls(c)
        textures.values.forEach { (a, b) -> a.recycle(); b.recycle() }
        selectedIndex?.takeIf { it in visible }?.let { drawName(c, rolls[it].name, TapeBoxGeometry.rollX(it, scroll)) }
        b
    }

    private fun grain(c: Canvas, x: Float, y: Float, w: Float, h: Float, seed: Long, color: Int) {
        var state = seed
        fun random(): Float { state = (state * 1664525L + 1013904223L) and 0xFFFFFFFFL
            return (state.toDouble() / 4294967296.0).toFloat() }
        val p = paint(color).apply { style = Paint.Style.STROKE; strokeWidth = .6f }
        repeat((h / 2.2f).roundToInt()) { i ->
            val base = y + i * 2.2f + random() * 1.2f
            val amp = .4f + random() * 1.2f; val f = .02f + random() * .03f; val phase = random() * 6
            p.alpha = (Color.alpha(color) * (.35f + random() * .65f)).roundToInt()
            val path = Path(); var t = 0f
            while (t <= w) { val py = base + sin(t * f + phase) * amp
                if (t == 0f) path.moveTo(x, py) else path.lineTo(x + t, py); t += 3 }
            c.drawPath(path, p)
        }
    }
    private fun drawBack(c: Canvas) {
        c.drawRect(10f, 0f, widthDp - 10, 96f, gradient(0f, 0f, 0f, 96f, 0xFFC8AB80.toInt(), 0xFFA98A5F.toInt()))
        grain(c, 10f, 0f, widthDp - 20, 96f, 5, 0x295C3E1E)
        rect(c, 10f, 0f, widthDp - 10, 1.2f, 0xFFE2CDA6.toInt())
        rect(c, 10f, 1.2f, widthDp - 10, 2.4f, 0xFFC6AA7D.toInt())
        rect(c, 10f, 2.4f, widthDp - 10, 3.4f, 0xFFE2CDA6.toInt())
        c.drawRect(10f, 32f, widthDp - 10, 58f, gradient(0f,32f,0f,58f,0x00322210,0x38322210))
        if (rolls.isEmpty()) {
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF5B5046.toInt(); textSize = 12f * fontScale }
            val text = TextUtils.ellipsize("직접 만든 테이프를 여기에 담아 둘 수 있어", p, widthDp - 40, TextUtils.TruncateAt.END).toString()
            c.drawText(text, (widthDp - p.measureText(text)) / 2, 34f, p)
        }
    }
    private fun drawFront(c: Canvas) {
        c.drawRect(0f,54f,widthDp,96f,gradient(0f,54f,0f,96f,0xFFDFC79F.toInt(),0xFFCDB184.toInt()))
        grain(c,0f,58f,widthDp,38f,17,0x2B6E4A24)
        var y = 54f
        listOf(0xFFEFDCB8L to 1.1f, 0xFFB99468L to .9f, 0xFFEAD5AEL to 1.1f).forEach { (color, h) ->
            rect(c,0f,y,widthDp,y+h,color.toInt()); y += h }
        rect(c,0f,57.1f,widthDp,57.8f,0x59FFF8E6)
        rect(c,0f,95f,widthDp,96f,0x1F281A0C)
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color=0xE0543618.toInt(); textSize=10.5f*fontScale; typeface=Typeface.create("sans-serif",Typeface.BOLD) }
        val count = if (personal) "${rolls.size} / 10" else "${rolls.size}"
        val right = widthDp - 16; val countW = p.measureText(count)
        c.drawText(count,right-countW,88f,p)
        val label = TextUtils.ellipsize(title,p,(right-countW-24).coerceAtLeast(1f),TextUtils.TruncateAt.END).toString()
        c.drawText(label,16f,88f,p)
    }
    internal fun drawWalls(c: Canvas) {
        for (side in 0..1) { val x = if (side == 1) widthDp - 10 else 0f
            rect(c,x,0f,x+10,96f,0xFFDCC39B.toInt())
            listOf(Triple(0xFFEFDCB8.toInt(),0f,3f),Triple(0xFFB99468.toInt(),3f,2f),
                Triple(0xFFE8D1A8.toInt(),5f,3f),Triple(0xFFB99468.toInt(),8f,1f)).forEach { (color,o,w) ->
                val l=x+if(side==1) 10-o-w else o; rect(c,l,0f,l+w,96f,color) }
            val edge=if(side==1)x else x+10; val end=if(side==1)x-6 else x+16
            c.drawRect(min(edge,end),0f,max(edge,end),54f,gradient(edge,0f,end,0f,0x33281A0C,0x00281A0C))
        }
    }

    /** 롤 전용 텍스처. 기존 색/비율 상수를 공유하고 90도 회전해 재료 길이를 세로로 둔다. */
    internal fun surface(t: TapeRollDesign, opaque: Boolean): Bitmap {
        val period = 34f * if(t.photo != null) 1f else if(t.kind == MaskingTapePatternKind.STRIPE) MASKING_TAPE_STRIPE_PITCH_RATIO else MASKING_TAPE_PATTERN_PITCH_RATIO
        val length=period*ceil(160f/period)
        val b=Bitmap.createBitmap((34*density).roundToInt(),(length*density).roundToInt(),Bitmap.Config.ARGB_8888)
        val c=Canvas(b);c.scale(density,density);c.translate(34f,0f);c.rotate(90f)
        if(opaque) rect(c,0f,0f,length,34f,if(t.photo!=null) 0xFFF3ECDF.toInt() else rgb(t.base))
        if(t.photo!=null) {
            val shader=BitmapShader(t.photo,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
            shader.setLocalMatrix(Matrix().apply { setScale(34f/t.photo.width,34f/t.photo.height) })
            val p=paint(Color.WHITE).apply { this.shader=shader;alpha=(MASKING_TAPE_PHOTO_ALPHA*255).toInt() }
            c.drawRect(0f,0f,length,34f,p);if(opaque)c.drawRect(0f,0f,length,34f,p)
        } else {
            rect(c,0f,0f,length,34f,rgb(t.base,t.alpha)); drawPattern(c,t,length,34f)
        }
        return b
    }
    /** 폭 방향 두 줄만 붙인 테이프와 같은 가운데 기준이다. 길이 방향은 감긴 무늬의 이음매가 맞도록 기존 시작점을 유지한다. */
    internal fun drawPattern(c: Canvas,t: TapeRollDesign,w: Float,h: Float) {
        val p=paint(rgb(t.pattern,if(t.kind==MaskingTapePatternKind.PLAIN) MASKING_TAPE_PLAIN_FIBER_ALPHA else MASKING_TAPE_PATTERN_ALPHA))
        fun line(x:Float,y:Float,x1:Float,y1:Float,sw:Float,round:Boolean=false){ p.strokeWidth=sw;p.strokeCap=if(round)Paint.Cap.ROUND else Paint.Cap.BUTT;c.drawLine(x,y,x1,y1,p) }
        val pitch=h*MASKING_TAPE_PATTERN_PITCH_RATIO
        when(t.kind){
            MaskingTapePatternKind.GRID -> { var x=pitch/2;while(x<w){line(x,0f,x,h,h*MASKING_TAPE_GRID_LINE_WIDTH_RATIO);x+=pitch};forEachMaskingTapeRow(h,t.kind) {_,y->line(0f,y,w,y,h*MASKING_TAPE_GRID_LINE_WIDTH_RATIO)} }
            MaskingTapePatternKind.STRIPE -> {var x=-h;while(x<w+h){line(x,0f,x+h,h,h*MASKING_TAPE_STRIPE_WIDTH_RATIO);x+=h*MASKING_TAPE_STRIPE_PITCH_RATIO} }
            MaskingTapePatternKind.PLAIN -> listOf(.32f,.68f).forEach { line(0f,h*it,w,h*it,h*.03f) }
            else -> forEachMaskingTapeRow(h,t.kind) {row,y->var x=pitch/2+if(row==0)0f else pitch/2;while(x<w){
                when(t.kind){
                    MaskingTapePatternKind.DOT -> c.drawCircle(x,y,h*MASKING_TAPE_DOT_RADIUS_RATIO,p)
                    MaskingTapePatternKind.STAR -> {val s=h*MASKING_TAPE_STAR_SIZE_RATIO;val half=s/2;val d=half*.6f
                        line(x-half,y,x+half,y,s*.16f,true);line(x,y-half,x,y+half,s*.16f,true)
                        line(x-d,y-d,x+d,y+d,s*.16f*.7f,true);line(x-d,y+d,x+d,y-d,s*.16f*.7f,true) }
                    MaskingTapePatternKind.HEART -> {val a=h*MASKING_TAPE_HEART_SIZE_RATIO/2;val top=y-a*.5f
                        val path=Path().apply {moveTo(x,y+a);cubicTo(x-a*1.3f,y,x-a*.6f,top-a*.6f,x,top);cubicTo(x+a*.6f,top-a*.6f,x+a*1.3f,y,x,y+a);close()};c.drawPath(path,p) }
                    else -> Unit
                };x+=pitch} }
        }
    }
    private fun row(c: Canvas, tex: Bitmap,u:Float,x:Float,y:Float) {
        val sy=(floor(u*density).toInt()%tex.height+tex.height)%tex.height
        c.drawBitmap(tex,Rect(0,sy,tex.width,sy+1),RectF(x,y,x+34f,y+1/density),null)
    }
    internal fun drawRoll(c:Canvas,t:TapeRollDesign,tex:Bitmap,x:Float,length:Float=12f){
        c.drawOval(RectF(x+18.7f-25.5f,60.1f,x+18.7f+25.5f,66.34f),paint(0x293C2A16))
        val first=(12*density).roundToInt();val last=(64*density).roundToInt()
        for(yd in first until last){val y=yd/density;val phi=asin((((yd+.5f)/density-38)/26).coerceIn(-1f,1f));val xx=x+7.8f*cos(phi)
            row(c,tex,TapeBoxGeometry.rollU(length,phi),xx,y)
            val lit=cos(phi+.32f);rect(c,xx,y,xx+34,y+1/density,rgb(0x302010,.05f+(1-lit)*.55f))
            val hi=max(0f,lit).pow(10)*.10f;if(hi>.004f)rect(c,xx,y,xx+34,y+1/density,rgb(0xFFFCF4,hi))
        }
        val right=Path().apply {moveTo(x+34,12f);arcTo(RectF(x+34-7.8f,12f,x+34+7.8f,64f),-90f,180f,false);lineTo(x+28,64f);lineTo(x+28,12f);close()}
        c.drawPath(right,gradient(x+28,0f,x+41.8f,0f,0x00281A0C,0x4D281A0C))
        fun oval(kx:Float,ky:Float,color:Int,dx:Float=0f)=c.drawOval(RectF(x+dx-7.8f*kx,38-26*ky,x+dx+7.8f*kx,38+26*ky),paint(color))
        oval(1f,1f,scaledColor(if(t.photo!=null)0xD9CBB4 else t.base,.88f))
        val p=paint(0x2E46341E).apply {style=Paint.Style.STROKE;strokeWidth=.6f}
        for(i in 1..8){val k=.6f+.4f*i/8;c.drawOval(RectF(x-7.8f*k,38-26*k,x+7.8f*k,38+26*k),p)}
        p.color=0x59302010;p.strokeWidth=.8f;c.drawOval(RectF(x-7.8f,12f,x+7.8f,64f),p)
        oval(.58f,.58f,0xFFB89268.toInt());oval(.47f,.48f,0xA8342618.toInt(),7.8f*.06f)
    }
    internal fun tailPath(x:Float,length:Float=12f):Path = Path().apply {
        moveTo(x,54f);lineTo(x+34,54f)
        MASKING_TAPE_TORN_EDGE_Y_FRACTIONS.indices.forEach { i -> lineTo(x+34*(1-MASKING_TAPE_TORN_EDGE_Y_FRACTIONS[i]),54+length+34*MASKING_TAPE_TORN_EDGE_X_OFFSET_FRACTIONS[i]) };close()
    }
    internal fun drawTail(c:Canvas,tex:Bitmap,rollX:Float,length:Float=12f){
        val x=rollX+7.8f*cos(TapeBoxGeometry.lipAngle);val path=tailPath(x,length)
        c.drawPath(path,paint(0x01000000).apply {setShadowLayer(2.2f,.6f,1.2f,0x383A2814)})
        c.save();c.clipPath(path)
        for(yd in floor(54*density).toInt() until ceil((54+length+34*.3f)*density).toInt()) row(c,tex,TapeBoxGeometry.stripU(length,(yd+.5f)/density),x,yd/density)
        rect(c,x,54f,x+34,55.4f,0x33342412);rect(c,x,55.4f,x+34,56.4f,0x33FFFAF0);c.restore()
    }
    internal fun drawName(c:Canvas,name:String,rollX:Float){
        val p=TextPaint(Paint.ANTI_ALIAS_FLAG).apply {color=inkArgb;textSize=12*fontScale;typeface=Typeface.create("sans-serif",Typeface.BOLD)}
        val maxWidth=min(180f,widthDp-16);val text=TextUtils.ellipsize(name,p,maxWidth-18,TextUtils.TruncateAt.END).toString()
        val w=min(maxWidth,p.measureText(text)+18);val h=p.fontMetrics.descent-p.fontMetrics.ascent+11
        val cx=rollX+7.8f*.7f+17;val left=(cx-w/2).coerceIn(8f,widthDp-8-w);val top=92-h
        val bg=paint(0xFFFBF6EA.toInt()).apply {setShadowLayer(2f,0f,1f,0x403A2A14)}
        c.drawRect(left,top,left+w,top+h,bg)
        paper?.let { val shader=BitmapShader(it,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
            shader.setLocalMatrix(Matrix().apply {setScale(240f/it.width,240f/it.width)})
            c.drawRect(left,top,left+w,top+h,Paint().apply {this.shader=shader}) }
        c.drawRect(left+.5f,top+.5f,left+w-.5f,top+h-.5f,paint(0xFFD8C8AA.toInt()).apply {style=Paint.Style.STROKE;strokeWidth=1f})
        c.drawText(text,left+9,top+5-p.fontMetrics.ascent,p)
    }
}
