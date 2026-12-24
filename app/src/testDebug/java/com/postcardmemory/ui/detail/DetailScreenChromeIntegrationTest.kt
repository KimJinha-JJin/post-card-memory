package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.SavedStateHandle
import com.postcardmemory.data.MemoryBookmark
import com.postcardmemory.data.MemoryBookmarkDao
import com.postcardmemory.data.MemoryBookmarkRepository
import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardDao
import com.postcardmemory.data.PostcardRepository
import com.postcardmemory.ui.bookmark.MemoryBookmarkViewModel
import com.postcardmemory.utils.DoodlePoint
import com.postcardmemory.utils.HandDrawnPatternMotif
import com.postcardmemory.utils.HandDrawnPatternStashResult
import com.postcardmemory.utils.HandDrawnPatternStashStorage
import com.postcardmemory.utils.PostcardDeletionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowToast
import java.io.File
import java.lang.reflect.Proxy
import java.time.Duration

/**
 * 171일차 DetailScreen 1차 책임 분리의 회귀 방지. 실제 DetailScreen + 실제 ViewModel을 띄워
 * 상단 기능바·더보기 메뉴·확인/결과/날짜 창·공유 창·저장 진행 표시가 예전과 같은 문구와
 * 동작으로 연결돼 있는지 본다. DAO만 메모리 Fake이고 Room·기기·사용자 저장소에는 닿지 않는다.
 *
 * 각 장면의 접근성 정보(문구·자리·활성 여부)를 build/reports/detail-chrome 에 남겨, 구조를 바꿀 때
 * 변경 전후 기록을 그대로 비교할 수 있게 한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class DetailScreenChromeIntegrationTest {
    @get:Rule val temp = TemporaryFolder()

    private val width = 390
    private val height = 844
    private lateinit var root: View
    private lateinit var vm: DetailViewModel
    private lateinit var files: File
    private var prepareFiles: (File) -> Unit = {}
    private val daoCalls = mutableListOf<String>()
    private var navigatedBack = 0
    private var step = 0
    private var forcedStateKept: () -> Boolean = { true }

    private fun windows(): List<View> = WindowInspector.getGlobalWindowViews().filter { it.isShown }

    private fun nodes(view: View): List<SemanticsNode> {
        val out = mutableListOf<SemanticsNode>()
        fun walk(node: SemanticsNode) { out += node; node.children.forEach(::walk) }
        fun visit(v: View) {
            val getter = v.javaClass.methods.firstOrNull { it.name == "getSemanticsOwner" && it.parameterCount == 0 }
            if (getter != null) walk((getter.invoke(v) as SemanticsOwner).unmergedRootSemanticsNode)
            else if (v is ViewGroup) (0 until v.childCount).forEach { visit(v.getChildAt(it)) }
        }
        visit(view)
        return out
    }

    private fun allNodes() = windows().flatMap(::nodes)
    private fun text(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }.orEmpty()
    private fun description(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()
    /**
     * 안 보이면 실패한다. CI 로그에는 예외 종류와 줄 번호만 남으므로 원인을 종류로 구분한다:
     * TimeoutException = 늦게라도 나타남, IllegalStateException = 저장 상태가 이미 바뀜, AssertionError = 끝까지 안 나타남.
     */
    private fun assertShows(label: String) {
        if (shows(label)) return
        fun state() = "초안=${vm.draftSaveStatus.value} 레이아웃=${vm.layoutUpdateState.value} 배경=${vm.backgroundUpdateState.value}"
        fun texts() = allNodes().map { description(it).ifEmpty { text(it) } }.filter { it.isNotEmpty() }
        val before = "[$label] 안 보임 / ${state()} / ${texts()}"
        val kept = forcedStateKept()
        val late = if (kept) (1..50).firstOrNull { tick(); shows(label) } else null
        val failure: Throwable = when {
            !kept -> IllegalStateException(before)
            late != null -> java.util.concurrent.TimeoutException("$before / ${late}번째 갱신에 나타남")
            else -> AssertionError("$before / 끝까지 안 나타남 ${texts()}")
        }
        failure.stackTrace = failure.stackTrace.dropWhile { it.methodName.startsWith("assertShows") }.toTypedArray()
        throw failure
    }

    private fun shows(label: String) = allNodes().any { text(it) == label || description(it) == label }

    private fun tick(millis: Long = 100) {
        Snapshot.sendApplyNotifications()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))
        root.draw(Canvas(Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)))
    }

    private fun await(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            tick()
            if (condition()) return
            Thread.sleep(5)
        }
        fail("대기 실패: $label / ${allNodes().map { description(it).ifEmpty { text(it) } }.filter { it.isNotEmpty() }.take(60)}")
    }

    /** 가장 위 창부터 찾아 누른다. */
    private fun click(label: String) {
        val node = windows().asReversed().asSequence()
            .mapNotNull { w -> nodes(w).firstOrNull { text(it) == label || description(it) == label } }
            .firstOrNull() ?: error("행동 없음: $label")
        val owner = generateSequence(node) { it.parent }.first { it.config.getOrNull(SemanticsActions.OnClick) != null }
        assertFalse("[$label] 꺼진 버튼", SemanticsProperties.Disabled in owner.config)
        assertTrue(owner.config.getOrNull(SemanticsActions.OnClick)!!.action!!.invoke())
        repeat(6) { tick() }
    }

    private fun enabled(label: String): Boolean {
        val node = allNodes().first { description(it) == label }
        val owner = generateSequence(node) { it.parent }.first { it.config.getOrNull(SemanticsActions.OnClick) != null }
        return SemanticsProperties.Disabled !in owner.config
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> force(field: String, value: T) {
        val flow = DetailViewModel::class.java.getDeclaredField(field).apply { isAccessible = true }.get(vm) as MutableStateFlow<T>
        flow.value = value
        forcedStateKept = { flow.value == value }
        repeat(6) { tick() }
    }

    private val reports by lazy {
        File(if (File("src/main").exists()) "build" else "app/build", "reports/detail-chrome").apply { mkdirs() }
    }

    /** 지금 보이는 모든 창의 그림과 접근성 정보를 남긴다. */
    private fun record(name: String) {
        val id = "%02d-%s".format(step++, name)
        val lines = mutableListOf<String>()
        windows().forEachIndexed { index, window ->
            lines += "== window $index ${window.width}x${window.height}"
            for (n in nodes(window)) {
                val box = n.boundsInRoot
                val config = n.config.map { (key, value) ->
                    if (value is androidx.compose.ui.semantics.AccessibilityAction<*>) "${key.name}(${value.label})" else "${key.name}=$value"
                }.filterNot { it.contains("@") || it.contains("Lambda") }.sorted()
                lines += "${box.left},${box.top},${box.right},${box.bottom} ${config.joinToString("; ")}"
            }
            if (window.width > 0 && window.height > 0) {
                val bitmap = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
                window.draw(Canvas(bitmap))
                File(reports, "$id-w$index.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        File(reports, "$id.txt").writeText(lines.joinToString("\n"))
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> fake(type: Class<T>, block: (String) -> Any?): T =
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, m, _ -> block(m.name) } as T

    private fun screen(start: Int, block: () -> Unit) {
        step = start
        RuntimeEnvironment.setQualifiers("w${width}dp-h${height}dp-mdpi")
        val controller = Robolectric.buildActivity(ComponentActivity::class.java)
        // 시험용 제목줄이 상단 기능바를 가리지 않게 한다.
        controller.get().setTheme(android.R.style.Theme_Material_Light_NoActionBar)
        controller.setup().visible()
        val exit = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            // 계속 도는 진행 표시가 있어도 시간이 흐르도록 프레임 간격을 고정한다(기본값은 같은 시각에 끝없이 다시 그린다).
            ShadowChoreographer.setPaused(true)
            ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
            val activity = controller.get()
            val build = File(if (File("src/main").exists()) "build" else "app/build")
            val resource = File(build, "intermediates/linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_")
            AssetManager::class.java.getDeclaredMethod("addAssetPath", String::class.java).invoke(activity.assets, resource.absolutePath)
            files = temp.newFolder()
            prepareFiles(files)
            val cache = temp.newFolder()
            val context = object : ContextWrapper(activity) {
                override fun getFilesDir() = files
                override fun getCacheDir() = cache
            }
            val photo = File(files, "fixture.png")
            Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply {
                eraseColor(0xFF9CC7D8.toInt())
                photo.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
                recycle()
            }
            val card = Postcard(id = 77, imagePath = photo.absolutePath, title = "검증용 엽서", layoutStyle = "POLAROID", capturedAt = 1_700_000_000_000L)
            val dao = fake(PostcardDao::class.java) {
                synchronized(daoCalls) { daoCalls += it }
                when (it) {
                    "getPostcardById" -> card
                    "getAllPostcards", "getFutureMailPostcards" -> flowOf(listOf(card))
                    "toString" -> "FakePostcardDao"
                    else -> Unit
                }
            }
            val repository = PostcardRepository(dao)
            vm = DetailViewModel(repository, PostcardDeletionManager(context, repository), context, exit)
            val bookmarks = MemoryBookmarkViewModel(
                MemoryBookmarkRepository(fake(MemoryBookmarkDao::class.java) {
                    when (it) {
                        "observe" -> flowOf(null)
                        "observeAll" -> flowOf(emptyList<MemoryBookmark>())
                        "get" -> null
                        else -> Unit
                    }
                }),
                SavedStateHandle()
            )
            activity.setContent {
                CompositionLocalProvider(LocalContext provides context) {
                    DetailScreen(77, { navigatedBack++ }, vm, bookmarks)
                }
            }
            root = activity.findViewById(android.R.id.content)
            await("엽서 로드") { vm.postcard.value != null && shows("배경 편집") && enabled("공유") }
            repeat(5) { tick() }
            block()
        } finally {
            controller.pause().stop().destroy()
            exit.cancel()
            repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }
        }
    }

    @Test
    fun topBar_tabs_flip_andSaveProgress() = screen(0) {
        record("open")
        assertTrue(allNodes().any { it.config.getOrNull(SemanticsProperties.PaneTitle) == "엽서 꾸미기" })
        val tabs = allNodes().map(::description).filter { it.endsWith(" 편집") }.distinct()
        assertEquals("꾸미기 탭 일곱 개", 7, tabs.size)
        for ((i, tab) in tabs.withIndex()) { click(tab); repeat(6) { tick() }; record("tab$i") }
        click(tabs.first()); repeat(6) { tick() }

        click("뒷면으로 뒤집기"); repeat(12) { tick() }; record("back-face")
        click("앞면으로 뒤집기"); repeat(12) { tick() }
        assertShows("뒷면으로 뒤집기")

        // 저장 진행 표시: 저장 중과 실패는 남고, "저장됨"은 잠깐 뒤 스스로 사라진다.
        force("_draftSaveStatus", DraftSaveStatus.Saving); assertShows("꾸미기 저장 중…"); record("draft-saving")
        force("_draftSaveStatus", DraftSaveStatus.Failed); assertShows("꾸미기를 저장하지 못했어"); record("draft-failed")
        force("_draftSaveStatus", DraftSaveStatus.Saved); assertShows("✓ 편집 내용 임시 저장됨"); record("draft-saved")
        repeat(25) { tick() }; assertFalse(shows("✓ 편집 내용 임시 저장됨"))
        force("_layoutUpdateState", LayoutUpdateState.Saving); assertShows("레이아웃 저장 중...")
        listOf("뒤로", "뒷면으로 뒤집기", "꾸미기 완료 저장", "공유", "파일 내보내기", "더보기").forEach {
            assertFalse("[$it] 저장 중에는 꺼진다", enabled(it))
        }
        record("layout-saving"); force("_layoutUpdateState", LayoutUpdateState.Idle)
        force("_backgroundUpdateState", BackgroundUpdateState.Saving); assertShows("배경 저장 중..."); record("background-saving")
        force("_backgroundUpdateState", BackgroundUpdateState.Idle)
        force("_shareState", ShareState.Preparing); assertShows("공유 준비 중"); record("share-preparing")
        force("_shareState", ShareState.Idle)
        force("_exportState", ExportState.Exporting); assertShows("파일 내보내는 중"); record("exporting")
        force("_exportState", ExportState.Idle)
        assertTrue(enabled("공유") && enabled("파일 내보내기"))

        click("뒤로"); await("화면 나가기") { navigatedBack == 1 }
    }

    @Test
    fun menuAndFutureMailDialogs_keepCancelAndConfirm() = screen(30) {
        click("더보기"); record("menu")
        assertTrue(shows("기억 책갈피 만들기") && shows("미래 우체통") && shows("삭제"))
        click("삭제"); assertTrue(shows("이 엽서를 삭제할까?")); assertFalse("메뉴는 닫힌다", shows("미래 우체통")); record("delete")
        click("취소"); assertFalse(shows("이 엽서를 삭제할까?")); assertFalse("deletePostcardById" in daoCalls)

        click("더보기"); click("미래 우체통"); assertTrue(shows("이 엽서를 언제 다시 만나고 싶어?")); record("future-date")
        click("취소"); assertFalse(shows("이 엽서를 언제 다시 만나고 싶어?"))
        click("더보기"); click("미래 우체통"); click("다음")
        assertFalse("날짜 창은 닫힌다", shows("이 엽서를 언제 다시 만나고 싶어?"))
        assertTrue(shows("정말 보낼까?")); record("future-confirm")
        click("아직 안 보낼래"); assertFalse(shows("정말 보낼까?"))
        assertTrue("취소는 보내지 않는다", daoCalls.none { it.contains("uture") && it.startsWith("update") || it.startsWith("send") })
        val before = daoCalls.size
        click("더보기"); click("미래 우체통"); click("다음"); click("엽서 보내기")
        await("보내기 실행") { synchronized(daoCalls) { daoCalls.drop(before).isNotEmpty() } }
        assertFalse(shows("정말 보낼까?"))
    }

    @Test
    fun deleteConfirm_deletesOnceAndLeaves() = screen(40) {
        click("더보기"); click("삭제"); click("삭제")
        await("삭제 실행") { synchronized(daoCalls) { "deletePostcardById" in daoCalls } }
        await("화면 나가기") { navigatedBack == 1 }
        assertEquals(1, daoCalls.count { it == "deletePostcardById" })
    }

    @Test
    fun resultDialogs_resetOnlyTheirOwnState() = screen(50) {
        fun check(field: String, value: Any, title: String, body: String, idle: () -> Boolean) {
            force(field, value); assertTrue(title, shows(title)); assertTrue(body, shows(body)); record("result-$field-${value.javaClass.simpleName}")
            click("확인"); assertFalse(title, shows(title)); assertTrue("[$field] 대기 상태로", idle())
        }
        check("_exportState", ExportState.Success(Uri.EMPTY), "저장 완료!", "1:1 포스트카드 이미지를 휴대폰 갤러리에 저장했어.\n\nPictures/PostcardMemory 앨범에서 확인할 수 있어.") { vm.exportState.value is ExportState.Idle }
        check("_exportState", ExportState.Error("내보내기 오류"), "저장하지 못했어", "내보내기 오류") { vm.exportState.value is ExportState.Idle }
        check("_backgroundUpdateState", BackgroundUpdateState.Error("배경 오류"), "배경을 저장하지 못했어", "배경 오류") { vm.backgroundUpdateState.value is BackgroundUpdateState.Idle }
        check("_layoutUpdateState", LayoutUpdateState.Error("레이아웃 오류"), "레이아웃을 저장하지 못했어", "레이아웃 오류") { vm.layoutUpdateState.value is LayoutUpdateState.Idle }
    }

    @Test
    fun stashedPatternRemoval_asksFirst_andOnlyRemovesOnConfirm() {
        val motif = HandDrawnPatternMotif(listOf(listOf(DoodlePoint(0.1f, 0.1f), DoodlePoint(0.8f, 0.9f))))
        prepareFiles = { assertTrue(HandDrawnPatternStashStorage.stash(it, motif, now = 1L) is HandDrawnPatternStashResult.Saved) }
        screen(70) {
            fun stash() = HandDrawnPatternStashStorage.read(files).entries
            click("배경 편집")
            await("보관함 읽기") { vm.handDrawnStash.value.entries.isNotEmpty() }
            vm.useStashedHandDrawnPattern(stash().single().hash)
            await("보관 무늬 선택") { shows("보관함에서 빼기") }
            repeat(20) { tick() }
            click("보관함에서 빼기"); assertTrue(shows("이 무늬를 보관함에서 뺄까?")); record("remove-pattern")
            click("취소"); assertFalse(shows("이 무늬를 보관함에서 뺄까?")); assertEquals(1, stash().size)
            click("보관함에서 빼기"); click("빼기")
            await("보관함에서 빠짐") { stash().isEmpty() }
            assertFalse(shows("이 무늬를 보관함에서 뺄까?"))
        }
    }

    @Test
    fun shareSheet_opensFromTopBar_andGuardsMissingFile() = screen(60) {
        click("공유")
        await("공유 준비") { vm.shareState.value is ShareState.Ready }
        repeat(10) { tick() }; record("share-sheet")
        val shareButton = "공유하기"
        val file = (vm.shareState.value as ShareState.Ready).file
        val bytes = file.readBytes()
        file.delete()
        ShadowToast.reset()
        click(shareButton)
        assertEquals("공유 이미지를 준비하지 못했어", ShadowToast.getTextOfLatestToast())
        assertTrue("실패해도 창은 남는다", vm.shareState.value is ShareState.Ready)
        // 이 시험 환경에는 FileProvider가 등록돼 있지 않아, 주소를 못 만든 경우의 안내까지 확인한다.
        file.writeBytes(bytes)
        click(shareButton)
        assertEquals("엽서를 공유할 수 없어", ShadowToast.getTextOfLatestToast())
        vm.resetShareState(); repeat(6) { tick() }
        assertFalse(shows(shareButton))
    }
}
