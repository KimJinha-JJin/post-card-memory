package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.activity.compose.setContent
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import com.postcardmemory.data.*
import com.postcardmemory.ui.bookmark.MemoryBookmarkViewModel
import com.postcardmemory.utils.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.lang.reflect.Proxy
import java.time.Duration

/** 실제 DetailScreen + 실제 ViewModel, DAO만 메모리 Fake. Room/기기/사용자 저장소 접근 없음. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],manifest=Config.NONE,application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class TapeDetailIntegrationTest {
    @get:Rule val temp=TemporaryFolder()
    private lateinit var root:View
    private lateinit var vm:DetailViewModel
    private lateinit var files:File
    private var width=390;private var height=844
    private fun nodes(view:View=root):List<SemanticsNode> {
        val out=mutableListOf<SemanticsNode>()
        fun visit(v:View){
            val getter=v.javaClass.methods.firstOrNull {it.name=="getSemanticsOwner" && it.parameterCount==0}
            if(getter!=null){val owner=getter.invoke(v) as SemanticsOwner
                fun walk(n:SemanticsNode){out+=n;n.children.forEach(::walk)};walk(owner.unmergedRootSemanticsNode)
            }else if(v is ViewGroup)(0 until v.childCount).forEach {visit(v.getChildAt(it))}
        };visit(view);return out
    }
    private fun tick(){Snapshot.sendApplyNotifications();root.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));root.layout(0,0,width,height);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100));root.draw(Canvas(Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)))}
    // 엽서 로드·사진 복사는 실제 IO 스레드라 전체 스위트 부하에서 늦을 수 있다. 반복 횟수가 아니라 실제 시간(최대 20초)으로 기다린다.
    private fun await(label:String,condition:()->Boolean){val deadline=System.nanoTime()+20_000_000_000L;var n=0;while(n<80 || System.nanoTime()<deadline){tick();if(condition())return;n++;Thread.sleep(5)};fail("대기 실패: $label / postcard=${vm.postcard.value!=null} / nodes=${nodes().map {description(it).ifEmpty {text(it)}}.filter {it.isNotEmpty()}.take(40)}")}
    private fun text(n:SemanticsNode)=n.config.getOrNull(SemanticsProperties.Text)?.joinToString {it.text}.orEmpty()
    private fun description(n:SemanticsNode)=n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()
    private fun click(label:String,view:View=root){
        val n=nodes(view).firstOrNull {text(it)==label || description(it)==label}?:error("행동 없음: $label")
        val action=generateSequence(n){it.parent}.mapNotNull {it.config.getOrNull(SemanticsActions.OnClick)?.action}.firstOrNull()?:error("클릭 없음: $label")
        assertTrue(action());repeat(3){tick()}
    }
    private fun dialog():View=ShadowDialog.getLatestDialog()?.takeIf {it.isShowing}?.window?.decorView?:error("열린 Dialog 없음")
    @Suppress("UNCHECKED_CAST")
    private fun <T> fake(type:Class<T>,block:(String)->Any?):T=Proxy.newProxyInstance(type.classLoader,arrayOf(type)){_,m,_->block(m.name)} as T
    private fun screen(block:()->Unit){
        RuntimeEnvironment.setQualifiers("w${width}dp-h${height}dp-mdpi")
        val controller=Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
        val exit=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        try{
            val activity=controller.get()
            val build=File(if(File("src/main").exists())"build" else "app/build")
            val resource=File(build,"intermediates/linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_")
            AssetManager::class.java.getDeclaredMethod("addAssetPath",String::class.java).invoke(activity.assets,resource.absolutePath)
            files=temp.newFolder();val cache=temp.newFolder()
            val context=object:ContextWrapper(activity){override fun getFilesDir()=files;override fun getCacheDir()=cache}
            val photo=File(files,"fixture.png")
            Bitmap.createBitmap(100,100,Bitmap.Config.ARGB_8888).apply {eraseColor(0xFF9CC7D8.toInt());photo.outputStream().use {compress(Bitmap.CompressFormat.PNG,100,it)};recycle()}
            val card=Postcard(id=77,imagePath=photo.absolutePath,title="검증용 엽서",layoutStyle="POLAROID")
            val dao=fake(PostcardDao::class.java){when(it){"getPostcardById"->card;"getAllPostcards","getFutureMailPostcards"->flowOf(listOf(card));"toString"->"FakePostcardDao";else->Unit}}
            val repo=PostcardRepository(dao)
            vm=DetailViewModel(repo,PostcardDeletionManager(context,repo),context,exit)
            val bookmarks=MemoryBookmarkViewModel(MemoryBookmarkRepository(fake(MemoryBookmarkDao::class.java){when(it){"observe"->flowOf(null);"observeAll"->flowOf(emptyList<MemoryBookmark>());"get"->null;else->Unit}}),SavedStateHandle())
            val provider=ViewModelProvider(activity,object:ViewModelProvider.Factory {
                override fun <T:ViewModel> create(modelClass:Class<T>):T = (if(modelClass==DetailViewModel::class.java)vm else bookmarks) as T
            })
            provider[DetailViewModel::class.java];provider[MemoryBookmarkViewModel::class.java]
            activity.setContent {CompositionLocalProvider(LocalContext provides context){DetailScreen(77,{},vm,bookmarks)}}
            root=activity.findViewById(android.R.id.content)
            await("엽서 로드"){vm.postcard.value!=null && nodes().any {description(it)=="테이프 편집"}}
            click("테이프 편집")
            await("실제 상자"){nodes().any {description(it).startsWith("기본 프리셋, 7개")}}
            block()
        }finally{controller.pause().stop().destroy();exit.cancel()
            // 같은 JVM의 다음 Compose 화면 테스트가 남은 프레임 예약 상태를 물려받지 않도록 메인 루퍼를 비운다.
            repeat(10){shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))}}
    }
    @Test fun actualDetailScreenPullCreationStashAndAccessibleReorder()=screen {
        val box=nodes().first {description(it).startsWith("기본 프리셋, 7개")}.boundsInRoot
        val x=box.left+54;val y=box.top+38;val down=SystemClock.uptimeMillis()
        fun event(action:Int,dy:Float,time:Long){val e=MotionEvent.obtain(down,down+time,action,x,y+dy,0);root.dispatchTouchEvent(e);e.recycle();tick()}
        event(MotionEvent.ACTION_DOWN,0f,0);event(MotionEvent.ACTION_MOVE,32f,16);event(MotionEvent.ACTION_MOVE,100f,32)
        val output=File(if(File("src/main").exists())"build" else "app/build","reports/masking-tape-final").apply {mkdirs()}
        val image=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);root.draw(Canvas(image));File(output,"actual-detail-pull.png").outputStream().use {image.compress(Bitmap.CompressFormat.PNG,100,it)}
        event(MotionEvent.ACTION_UP,100f,48)
        await("복귀 뒤 편집창"){ShadowDialog.getLatestDialog()?.isShowing==true}
        assertTrue(vm.photoMaskingTapes.value.isEmpty())
        click("취소",dialog())
        assertTrue(vm.photoMaskingTapes.value.isEmpty())
        await("상자 복귀"){nodes().any {description(it).startsWith("기본 프리셋, 7개")}}
        // 실제 ACTION_CANCEL은 기준을 넘긴 상태여도 사용을 실행하면 안 된다.
        event(MotionEvent.ACTION_DOWN,0f,100);event(MotionEvent.ACTION_MOVE,100f,116);event(MotionEvent.ACTION_CANCEL,100f,132)
        repeat(10){tick()};assertTrue(ShadowDialog.getLatestDialog()?.isShowing!=true)
        // 드래그 대체 사용, 최초 편집 저장, 재진입 Back, 조준 Back을 구분한다.
        val firstRoll=nodes().first {description(it)=="민트 체크, 1/7"}
        assertTrue(firstRoll.config.getOrNull(SemanticsActions.OnClick)!!.action!!.invoke());repeat(3){tick()}
        click("쓰기");await("대체 사용 편집창"){ShadowDialog.getLatestDialog()?.isShowing==true}
        click("저장",dialog());await("조준 유지"){nodes().any {text(it)=="붙이기"}}
        click("편집");(ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed();repeat(4){tick()}
        assertTrue(nodes().any {text(it)=="붙이기"})
        (root.context as? ComponentActivity)?.onBackPressedDispatcher?.onBackPressed()
            ?: run {var c=root.context;while(c is ContextWrapper && c !is ComponentActivity)c=c.baseContext;(c as ComponentActivity).onBackPressedDispatcher.onBackPressed()}
        await("조준 뒤로 상자 복귀"){nodes().any {description(it).startsWith("기본 프리셋, 7개")}}
        assertTrue(vm.photoMaskingTapes.value.isEmpty())
        val final=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);root.draw(Canvas(final));File(output,"actual-detail-boxes.png").outputStream().use {final.compress(Bitmap.CompressFormat.PNG,100,it)}
        verifyCreationStashAndAccessibleReorder()
    }
    /** 당겨 쓰기 대체 경로 → 기존 조준·손 부착 → Undo/Redo 1건 → 관리 줄 없이 TalkBack 대체 선택·복제·삭제. */
    @Test fun actualDetailScreenAttachUndoRedoAndAccessiblePlacedSelection()=screen {
        val roll=nodes().first {description(it)=="민트 체크, 1/7"}
        assertTrue(roll.config.getOrNull(SemanticsActions.OnClick)!!.action!!.invoke());repeat(3){tick()}
        click("쓰기");await("최초 편집창"){ShadowDialog.getLatestDialog()?.isShowing==true}
        click("저장",dialog());await("조준"){nodes().any {text(it)=="붙이기"}}
        assertTrue("붙이기 전엔 엽서 데이터가 그대로",vm.photoMaskingTapes.value.isEmpty())
        click("붙이기");await("손 부착 완료"){vm.photoMaskingTapes.value.size==1 && nodes().any {description(it).startsWith("기본 프리셋, 7개")}}
        val placed=vm.photoMaskingTapes.value.single()
        assertEquals(MaskingTapeStyle.MINT_CHECK,placed.style)
        click("실행 취소");await("Undo"){vm.photoMaskingTapes.value.isEmpty()}
        click("다시 실행");await("Redo"){vm.photoMaskingTapes.value.map {it.id}==listOf(placed.id)}
        // 기존 썸네일 관리 줄은 없다. 직접 터치 대신 TalkBack 대체 선택 경로로 같은 테이프를 고른다.
        assertFalse(nodes().any {text(it)=="추가"})
        val panel=nodes().first {it.config.getOrNull(SemanticsActions.CustomActions)?.any {a->a.label=="붙인 테이프 선택"}==true}
        assertTrue(panel.config.getOrNull(SemanticsActions.CustomActions)!!.first {it.label=="붙인 테이프 선택"}.action())
        repeat(3){tick()};click("1. 민트 체크",dialog())
        await("선택"){vm.selectedMaskingTapeId.value==placed.id}
        click("복제");await("복제"){vm.photoMaskingTapes.value.size==2}
        click("삭제");await("삭제"){vm.photoMaskingTapes.value.size==1}
    }
    /** 159일차: 두 색 독립, HSV 취소·적용, 완성 창 왕복에도 초안 유지, 확정 전 저장 0회. */
    @Test fun tapeDesignColorsAndEditAgainKeepDraftWithoutSaving()=screen {
        fun ui()=dialog()
        val out=File(if(File("src/main").exists())"build" else "app/build","reports/masking-tape-final").apply {mkdirs()}
        fun shot(name:String,v:View=ui()){Bitmap.createBitmap(v.width,v.height,Bitmap.Config.ARGB_8888).also {v.draw(Canvas(it));File(out,"$name.png").outputStream().use {o->it.compress(Bitmap.CompressFormat.PNG,100,o)}}}
        fun bar(label:String)=nodes(ui()).first {description(it)==label && it.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)!=null}
        fun barState(label:String)=bar(label).config[SemanticsProperties.StateDescription]
        fun barAction(label:String,action:String){assertTrue(bar(label).config[SemanticsActions.CustomActions].first {it.label==action}.action());repeat(3){tick()}}
        fun untouched(){assertTrue(MaskingTapeStashStorage.read(files).entries.isEmpty());assertTrue(vm.photoMaskingTapes.value.isEmpty())}
        fun find(x:View):View? {
            if(x.javaClass.methods.any {it.name=="getSemanticsOwner" && it.parameterCount==0})return x
            if(x is ViewGroup)for(n in 0 until x.childCount)find(x.getChildAt(n))?.let {return it}
            return null
        }
        /** 색 바를 실제로 만진다. [to]가 있으면 끌고, [end]로 떼거나 취소한다. 끄는 중 상태를 돌려준다. */
        fun touchBar(label:String,from:Float,to:Float?=null,end:Int=MotionEvent.ACTION_UP):String {
            val b=bar(label).boundsInRoot;val target=find(ui())!!;val t=SystemClock.uptimeMillis();var dt=0L
            fun send(a:Int,f:Float){val e=MotionEvent.obtain(t,t+dt,a,b.left+11f+(b.width-22f)*f,b.center.y,0);target.dispatchTouchEvent(e);e.recycle();dt+=16;tick()}
            send(MotionEvent.ACTION_DOWN,from)
            if(to!=null)for(k in 1..6)send(MotionEvent.ACTION_MOVE,from+(to-from)*k/6)
            val during=barState(label);send(end,to?:from);repeat(4){tick()};return during
        }
        val off="색 바에 없는 색, 그대로 유지 중"
        click("테이프 만들기");click("직접 디자인",ui())
        assertEquals("기존 기본색은 가까운 색으로 바꾸지 않음",off,barState("바탕색"));assertEquals(off,barState("무늬색"))
        assertTrue("끄는 중 실시간 반영",touchBar("바탕색",.2f,.7f,MotionEvent.ACTION_CANCEL)!=off)
        assertEquals("끌기 취소는 원래 색",off,barState("바탕색"))
        touchBar("바탕색",.3f,5f/11f);assertEquals("끌어서 자석에 붙음","기본색 6번째",barState("바탕색"));assertEquals(off,barState("무늬색"))
        touchBar("바탕색",8f/11f);assertEquals("눌러서 고름","기본색 9번째",barState("바탕색"))
        touchBar("무늬색",.1f,4f/8f);assertEquals("기본색 5번째",barState("무늬색"));assertEquals("기본색 9번째",barState("바탕색"));untouched()
        click("취소",ui());click("테이프 만들기");click("직접 디자인",ui())
        assertEquals("취소한 디자인은 남지 않음",off,barState("무늬색"))
        barAction("바탕색","다음 기본색")
        assertEquals("기본색 1번째",barState("바탕색"));assertEquals("무늬색은 그대로",off,barState("무늬색"))
        // 무늬 없음에서도 무늬색을 고를 수 있다.
        click("무늬 없음",ui());barAction("무늬색","이전 기본색")
        assertEquals("기본색 9번째",barState("무늬색"));assertEquals("기본색 1번째",barState("바탕색"))
        shot("design-colors")
        // HSV: 열기→취소/뒤로가기는 그대로, 바꾸지 않고 적용해도 같은 색.
        val custom=ShadowDialog.getLatestDialog()
        click("무늬색 직접 고르기",ui());assertNotSame("직접 고르기 창",custom,ShadowDialog.getLatestDialog())
        (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed();repeat(4){tick()}
        fun inCustom(check:()->Unit){val v=custom.window!!.decorView;assertTrue(custom.isShowing)
            val before=nodes(v).filter {it.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)!=null}.associate {description(it) to it.config[SemanticsProperties.StateDescription]}
            assertEquals("기본색 1번째",before["바탕색"]);check()
        }
        fun state(label:String)=nodes(custom.window!!.decorView).first {description(it)==label && it.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)!=null}.config[SemanticsProperties.StateDescription]
        inCustom {assertEquals("뒤로가기는 원래 색","기본색 9번째",state("무늬색"))}
        // 실제 색상판을 눌러 바꾼 뒤 취소 → 유지, 적용 → 그 색만 바뀜.
        fun openAndTouch(){click("무늬색 직접 고르기",custom.window!!.decorView)
            val d=ShadowDialog.getLatestDialog();val v=d.window!!.decorView
            val hint=nodes(v).first {text(it).startsWith("색상판을 눌러서")}.boundsInRoot
            val composeView=find(v)!!
            val x=hint.left+60f;val y=hint.bottom+60f;val t=SystemClock.uptimeMillis()
            for((a,dt) in listOf(MotionEvent.ACTION_DOWN to 0L,MotionEvent.ACTION_UP to 30L)){val e=MotionEvent.obtain(t,t+dt,a,x,y,0);composeView.dispatchTouchEvent(e);e.recycle();tick()}
            repeat(5){tick()};shot("design-picker",v)
        }
        openAndTouch();click("취소",ShadowDialog.getLatestDialog().window!!.decorView)
        inCustom {assertEquals("취소는 원래 색","기본색 9번째",state("무늬색"))}
        openAndTouch();click("적용",ShadowDialog.getLatestDialog().window!!.decorView)
        inCustom {assertEquals("적용한 색은 바 밖의 사용자 색",off,state("무늬색"))}
        untouched()
        // 완성 창과 세 번 오가도 초안이 그대로이고 저장은 없다.
        click("다음",custom.window!!.decorView)
        var view=ui();shot("design-done")
        repeat(3){
            click("디자인 고치기",view);view=ui()
            assertEquals("기본색 1번째",barState("바탕색"));assertEquals(off,barState("무늬색"))
            assertFalse("고치기는 저장이 아님",nodes(view).any {text(it)=="담기"})
            untouched();click("다음",view);view=ui()
        }
        click("상자에 담기",view);click("담기",ui())
        await("보관"){MaskingTapeStashStorage.read(files).entries.size==1}
        val saved=MaskingTapeStashStorage.read(files).entries.single()
        assertEquals(0xFF2E2638L,saved.base);assertEquals(MaskingTapePatternKind.PLAIN,saved.kind)
        assertNotEquals(DOODLE_INK_GRADIENT_STOPS.last(),saved.pattern)
        // 다시 만들기는 기본값에서 시작한다.
        await("대화창 닫힘"){ShadowDialog.getLatestDialog()?.isShowing!=true}
        click("테이프 만들기");click("직접 디자인",ui());assertEquals(off,barState("바탕색"));click("취소",ui())
    }
    private fun verifyCreationStashAndAccessibleReorder() {
        repeat(2){
            click("테이프 만들기");click("직접 디자인",dialog());click("다음",dialog());click("상자에 담기",dialog());click("담기",dialog())
            await("보관 성공"){MaskingTapeStashStorage.read(files).entries.size==it+1}
            await("대화창 닫힘"){ShadowDialog.getLatestDialog()?.isShowing!=true}
        }
        val original=MaskingTapeStashStorage.read(files).entries.map {it.id}
        val roll=nodes().first {description(it)=="나만의 테이프, 2/2"}
        assertTrue(roll.config.getOrNull(SemanticsActions.OnClick)!!.action!!.invoke());repeat(3){tick()}
        click("순서 바꾸기")
        val moved=nodes().first {description(it)=="나만의 테이프, 2/2"}
        assertTrue(moved.config.getOrNull(SemanticsActions.CustomActions)!!.first {it.label=="앞으로 이동"}.action())
        repeat(3){tick()};click("완료")
        await("수동 순서 저장"){MaskingTapeStashStorage.read(files).entries.map {it.id}==original.reversed()}
        assertTrue(vm.photoMaskingTapes.value.isEmpty())
        // 평소 상자에서 첫 롤을 길게 눌러 띄운 뒤 오른쪽 칸으로 끌고 손을 떼면 즉시 저장된다.
        val before=MaskingTapeStashStorage.read(files).entries.map {it.id}
        val mine=nodes().first {description(it).startsWith("나만의 테이프, 2개")}.boundsInRoot
        val lx=mine.left+47f;val ly=mine.top+38f;val t0=SystemClock.uptimeMillis()
        fun touch(action:Int,x:Float){val e=MotionEvent.obtain(t0,SystemClock.uptimeMillis(),action,x,ly,0);root.dispatchTouchEvent(e);e.recycle();tick()}
        // 길게 누르기 판정 타이머는 Compose 포인터 입력이 기본 지연(실제 시간)으로 재므로,
        // 가짜 시계 tick 횟수가 아니라 실제 시간이 기준보다 충분히 지날 때까지 화면을 갱신하며 기다린다.
        touch(MotionEvent.ACTION_DOWN,lx)
        val pressedUntil=System.nanoTime()+(android.view.ViewConfiguration.getLongPressTimeout()+400)*1_000_000L
        var pressTicks=0;while(pressTicks<8 || System.nanoTime()<pressedUntil){tick();pressTicks++;Thread.sleep(5)}
        touch(MotionEvent.ACTION_MOVE,lx+30f);touch(MotionEvent.ACTION_MOVE,lx+60f);touch(MotionEvent.ACTION_MOVE,lx+70f)
        Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).also {b->root.draw(Canvas(b));File(if(File("src/main").exists())"build" else "app/build","reports/masking-tape-final/actual-detail-lift.png").outputStream().use {b.compress(Bitmap.CompressFormat.PNG,100,it)}}
        assertEquals("손을 떼기 전에는 저장하지 않음",before,MaskingTapeStashStorage.read(files).entries.map {it.id})
        touch(MotionEvent.ACTION_UP,lx+70f)
        await("길게 눌러 옮긴 순서 즉시 저장"){MaskingTapeStashStorage.read(files).entries.map {it.id}==before.reversed()}
        assertTrue("순서 바꾸기는 편집창·부착을 열지 않음",ShadowDialog.getLatestDialog()?.isShowing!=true && vm.photoMaskingTapes.value.isEmpty())
        // 길게 누르기 전에 아래로 움직이면 기존처럼 당기기(재정렬 아님) — 짧게 놓아 취소.
        val t1=SystemClock.uptimeMillis()
        fun pull(action:Int,dy:Float){val e=MotionEvent.obtain(t1,SystemClock.uptimeMillis(),action,lx,ly+dy,0);root.dispatchTouchEvent(e);e.recycle();tick()}
        pull(MotionEvent.ACTION_DOWN,0f);pull(MotionEvent.ACTION_MOVE,20f);repeat(8){tick()};pull(MotionEvent.ACTION_UP,20f);repeat(10){tick()}
        assertEquals("당기기 시작 뒤에는 길게 눌러도 순서 불변",before.reversed(),MaskingTapeStashStorage.read(files).entries.map {it.id})
        assertTrue(ShadowDialog.getLatestDialog()?.isShowing!=true)
    }
}
