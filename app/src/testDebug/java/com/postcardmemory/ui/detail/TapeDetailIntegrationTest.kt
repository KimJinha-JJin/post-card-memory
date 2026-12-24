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
import android.app.Dialog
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
    /** 171일차: 스티커 탭을 떠나면 선택이 풀리고, 다른 탭에 있을 때 되살아난 선택도 남지 않는다. 스티커 자체는 그대로다. */
    @Test fun stickerSelection_doesNotSurviveOutsideTheStickerTab()=screen {
        val text=TextStickerItem(text="오늘",outlineColorArgb=0xFFFFCCDDL)
        vm.setTextStickers(listOf(text))
        click("스티커 편집");await("스티커 탭"){nodes().any {description(it)=="사진 만들기"}}
        vm.setSelectedTextStickerId(text.id);repeat(5){tick()}
        assertEquals("탭 안에서는 선택 유지",text.id,vm.selectedTextStickerId.value)
        click("테이프 편집");await("탭을 떠나면 선택 해제"){vm.selectedTextStickerId.value==null}
        // 편집 초안을 되살릴 때처럼 다른 탭에서 선택이 들어오는 경우
        vm.setSelectedTextStickerId(text.id);await("밖에서 들어온 선택 해제"){vm.selectedTextStickerId.value==null}
        click("스티커 편집");await("다시 스티커 탭"){nodes().any {description(it)=="사진 만들기"}}
        repeat(5){tick()}
        assertEquals(null,vm.selectedTextStickerId.value)
        assertEquals(listOf(text.id),vm.textStickers.value.map {it.id})
    }
    /** 159일차: 두 색 독립, 완성 창 왕복에도 초안 유지, 확정 전 저장 0회. 160일차: 색 견본집 열기·고르기·처음 색·자유색 취소/적용(정확한 HEX). */
    @Test fun tapeDesignColorsAndEditAgainKeepDraftWithoutSaving()=screen {
        fun ui()=dialog()
        val out=File(if(File("src/main").exists())"build" else "app/build","reports/masking-tape-final").apply {mkdirs()}
        fun shot(name:String,v:View=ui()){Bitmap.createBitmap(v.width,v.height,Bitmap.Config.ARGB_8888).also {v.draw(Canvas(it));File(out,"$name.png").outputStream().use {o->it.compress(Bitmap.CompressFormat.PNG,100,o)}}}
        fun untouched(){assertTrue(MaskingTapeStashStorage.read(files).entries.isEmpty());assertTrue(vm.photoMaskingTapes.value.isEmpty())}
        // 160일차: 바탕색·무늬색은 공통 색 견본집(팬덱)으로 고른다. 실제 견본집 창을 열고 접근성 항목으로 누른다.
        fun deckButton(label:String,v:View)=nodes(v).first {description(it).startsWith("$label 색 견본집 펼치기")}
        fun hex(label:String,v:View)=description(deckButton(label,v)).substringAfterLast(' ')
        fun act(n:SemanticsNode){assertTrue(generateSequence(n){it.parent}.mapNotNull {it.config.getOrNull(SemanticsActions.OnClick)?.action}.first()());tick()}
        fun deck():View=ShadowDialog.getLatestDialog()!!.also {assertTrue("견본집 창이 열려 있어야 함",it.isShowing)}.window!!.decorView
        fun slots()=nodes(deck()).filter {description(it).isNotEmpty() && it.config.getOrNull(SemanticsActions.OnClick)!=null}
        fun openDeck(label:String,host:View){
            val before=ShadowDialog.getLatestDialog()
            act(deckButton(label,host))
            await("견본집 펼침"){ShadowDialog.getLatestDialog()!==before && ShadowDialog.getLatestDialog()!!.isShowing && slots().isNotEmpty()}
        }
        fun deckRoot(label:String)=nodes(deck()).first {description(it).startsWith("$label 색 견본집.")}
        fun roll(label:String,action:String){
            assertTrue(deckRoot(label).config[SemanticsActions.CustomActions].first {it.label==action}.action());tick()
            await("굴림 정착"){slots().isNotEmpty()}
        }
        /** 보이는 장 중에서 [match] 항목을 찾을 때까지 장을 넘긴다(앞쪽 끝까지, 그다음 뒤쪽 끝까지). */
        fun reach(label:String,match:(String)->Boolean):SemanticsNode{
            repeat(45){slots().firstOrNull {match(description(it))}?.let {return it};roll(label,"이전 장")}
            repeat(90){slots().firstOrNull {match(description(it))}?.let {return it};roll(label,"다음 장")}
            fail("견본을 찾지 못함");error("")
        }
        fun closeDeck(host:Dialog){
            (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
            await("견본집 접힘"){ShadowDialog.getLatestDialog()?.isShowing!=true && host.isShowing}
        }
        fun setHex(value:String){
            val field=nodes(deck()).first {description(it)=="HEX 색값"}
            assertTrue(field.config[SemanticsActions.SetText].action!!(androidx.compose.ui.text.AnnotatedString(value)));repeat(3){tick()}
        }

        click("테이프 만들기");click("직접 디자인",ui())
        val custom=ShadowDialog.getLatestDialog()!!
        val host=custom.window!!.decorView
        val baseStart=hex("바탕색",host);val patternStart=hex("무늬색",host)
        assertEquals("기존 기본색은 근사색으로 바꾸지 않음",com.postcardmemory.ui.fandeck.argbToHexText(MaskingTapeStyle.CUSTOM.baseColorArgb),baseStart)
        assertEquals(com.postcardmemory.ui.fandeck.argbToHexText(MaskingTapeStyle.CUSTOM.patternColorArgb),patternStart)
        // 열고 닫기만 하면 아무것도 바뀌지 않는다.
        openDeck("바탕색",host);shot("design-deck-open",deck());closeDeck(custom)
        assertEquals("열기·닫기는 색을 바꾸지 않음",baseStart,hex("바탕색",host));untouched()
        // 견본을 누르면 그 정확한 색, 견본집은 열린 채라 연달아 비교할 수 있다.
        openDeck("바탕색",host)
        act(reach("바탕색"){it.endsWith(" #2E2638")})
        assertEquals("#2E2638",hex("바탕색",host));assertTrue("고른 뒤에도 열린 채",ShadowDialog.getLatestDialog()!!.isShowing)
        act(reach("바탕색"){it.endsWith(" #FFFFFF")})
        assertEquals("#FFFFFF",hex("바탕색",host))
        act(reach("바탕색"){it.endsWith(" #2E2638")})
        assertEquals("#2E2638",hex("바탕색",host));assertEquals("무늬색은 그대로",patternStart,hex("무늬색",host))
        // 표지의 "처음 색"은 창을 열 때의 색으로 정확히 돌아간다.
        act(reach("바탕색"){it.startsWith("처음 색 ")})
        assertEquals(baseStart,hex("바탕색",host))
        act(reach("바탕색"){it.endsWith(" #2E2638")})
        closeDeck(custom);untouched()
        // 자유색: 잘못된 HEX는 적용이 막히고, 취소는 정확히 되돌리고, 적용은 입력값 그대로.
        openDeck("무늬색",host)
        act(reach("무늬색"){it=="직접 색 고르기"})
        setHex("#12ZZ")
        val apply=nodes(deck()).first {text(it)=="적용"}
        assertTrue("잘못된 HEX는 적용 막힘",generateSequence(apply){it.parent}.any {it.config.contains(SemanticsProperties.Disabled)})
        setHex("#112233")
        assertEquals("조절 중에는 미리보기","#112233",hex("무늬색",host))
        click("취소",deck())
        assertEquals("취소는 원래 색 그대로",patternStart,hex("무늬색",host))
        act(reach("무늬색"){it=="직접 색 고르기"})
        assertEquals("창을 열기만 해서는 바뀌지 않음",patternStart,hex("무늬색",host))
        setHex("#3a7bc8");click("적용",deck())
        assertEquals("적용은 입력 HEX 그대로","#3A7BC8",hex("무늬색",host))
        closeDeck(custom);untouched()
        click("무늬 없음",host)
        shot("design-colors",host)
        // 완성 창과 세 번 오가도 초안이 그대로이고 저장은 없다.
        click("다음",host)
        var view=ui();shot("design-done")
        repeat(3){
            click("디자인 고치기",view);view=ui()
            assertEquals("#2E2638",hex("바탕색",view));assertEquals("#3A7BC8",hex("무늬색",view))
            assertFalse("고치기는 저장이 아님",nodes(view).any {text(it)=="담기"})
            untouched();click("다음",view);view=ui()
        }
        click("상자에 담기",view);click("담기",ui())
        await("보관"){MaskingTapeStashStorage.read(files).entries.size==1}
        val saved=MaskingTapeStashStorage.read(files).entries.single()
        assertEquals(0xFF2E2638L,saved.base);assertEquals(MaskingTapePatternKind.PLAIN,saved.kind)
        assertEquals("자유색은 근사 없이 저장",0xFF3A7BC8L,saved.pattern)
        // 다시 만들기는 기본값에서 시작한다.
        await("대화창 닫힘"){ShadowDialog.getLatestDialog()?.isShowing!=true}
        click("테이프 만들기");click("직접 디자인",ui());assertEquals(baseStart,hex("바탕색",ui()));click("취소",ui())
    }
    /** 163일차: 실제 편집 화면(상태바·3버튼을 뺀 384×750dp)에서 스크롤 없이 도장 8종이 보이고, 인주를 묻힌 도장을 엽서로 끌어 찍는다. */
    @Test fun actualDetailScreenInkedStampIsDraggedOntoThePostcard(){width=384;height=750;screen {
        click("도장 편집");await("작업대"){nodes().any {description(it)=="강아지 미니 도장"}}
        repeat(10){tick()}
        val out=File(if(File("src/main").exists())"build" else "app/build","reports/stamp-bench-day164").apply {mkdirs()}
        fun shot(name:String){Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).also {root.draw(Canvas(it));File(out,"$name.png").outputStream().use {o->it.compress(Bitmap.CompressFormat.PNG,100,o)}}}
        shot("detail-rest")
        fun stampName(t:SealType)=t.label+if(t.isMiniStamp)" 미니 도장" else " 큰 소인"
        (SealType.entries.map(::stampName)+"잉크 색상").forEach {name->
            val b=nodes().first {text(it)==name||description(it)==name}.let {n->androidx.compose.ui.geometry.Rect(n.positionInRoot,androidx.compose.ui.geometry.Size(n.size.width.toFloat(),n.size.height.toFloat()))}
            assertTrue("스크롤 없이 보여야 함: $name $b",b.bottom<=height && b.right<=width)
        }
        click("하트 미니 도장");await("든 상태"){nodes().any {text(it)=="도장 찍기"}}
        repeat(3){tick()};shot("detail-ready")
        assertTrue("들기만 해서는 엽서가 그대로",vm.photoSeals.value.isEmpty())
        // 인주통 위에 떠 있는 도장 몸체를 실제 손가락 이벤트로 끈다
        val paw=nodes().first {description(it)=="강아지 미니 도장"}
        val stage=com.postcardmemory.ui.detail.inkpad.fitStampBenchStage(0.92f*width,1f)
        val cell=com.postcardmemory.ui.detail.inkpad.stampTouchRect(stage,0)
        val benchLeft=paw.positionInRoot.x-cell.left;val benchTop=paw.positionInRoot.y-cell.top
        val foot=com.postcardmemory.ui.detail.inkpad.inkpadPressPos(com.postcardmemory.ui.detail.inkpad.STAMP_BENCH_PAD_POS,null).let {stage.project(it[0],it[1],it[2])}
        val from=androidx.compose.ui.geometry.Offset(benchLeft+foot.x,benchTop+foot.y-25f)
        fun drag(toX:Float,toY:Float,name:String?){
            val sealsBefore=vm.photoSeals.value.size
            val t0=SystemClock.uptimeMillis();var t=0L
            fun ev(a:Int,x:Float,y:Float){MotionEvent.obtain(t0,t0+t,a,x,y,0).also {root.dispatchTouchEvent(it);it.recycle()};t+=16;tick()}
            ev(MotionEvent.ACTION_DOWN,from.x,from.y)
            for(k in 1..10)ev(MotionEvent.ACTION_MOVE,from.x+(toX-from.x)*k/10f,from.y+(toY-from.y)*k/10f)
            repeat(12){tick()}
            if(name!=null)shot(name)
            assertEquals("손을 떼기 전에는 찍히지 않는다",sealsBefore,vm.photoSeals.value.size)
            ev(MotionEvent.ACTION_UP,toX,toY)
        }
        drag(from.x+60f,from.y+30f,"drag-outside");repeat(40){tick()}
        assertTrue("엽서 밖에서 놓으면 찍지 않는다",vm.photoSeals.value.isEmpty());assertTrue(nodes().any {text(it)=="도장 찍기"})
        drag(150f,290f,"drag-over-postcard")
        await("닿는 순간 찍힘"){vm.photoSeals.value.isNotEmpty()};shot("drag-contact")
        repeat(60){tick()};shot("drag-done")
        val seal=vm.photoSeals.value.single()
        assertEquals(SealType.HEART,seal.type);assertEquals(0xFF252525L,seal.colorArgb);assertEquals(SealType.HEART.defaultScale,seal.scale,0f)
        assertFalse("한 번 찍으면 도장을 내려놓는다",nodes().any {text(it)=="도장 찍기"})
        assertTrue("찍은 도장이 골라져 있다",nodes().any {text(it)=="편집"})
        // 큰 소인도 같은 방식: 몸체를 누르면 인주에 묻고, 끌어서 놓은 자리에 하나만 찍힌다
        click(stampName(SealType.AIR_MAIL));await("큰 소인 준비"){nodes().any {text(it)=="도장 찍기"}};repeat(3){tick()};shot("large-ready")
        drag(190f,330f,"large-drag");await("큰 소인 찍힘"){vm.photoSeals.value.size==2};shot("large-contact")
        repeat(60){tick()};shot("large-done")
        assertEquals(SealType.AIR_MAIL,vm.photoSeals.value.last().type);assertEquals(1f,vm.photoSeals.value.last().scale,0f);assertEquals(2,vm.photoSeals.value.size)
        assertTrue(ShadowDialog.getLatestDialog()?.isShowing!=true)
    }}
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
