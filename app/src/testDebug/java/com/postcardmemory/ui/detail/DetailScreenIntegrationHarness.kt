package com.postcardmemory.ui.detail

import android.content.ContextWrapper
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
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
import com.postcardmemory.utils.PostcardDeletionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import java.io.File
import java.lang.reflect.Proxy
import java.time.Duration

/**
 * 실제 DetailScreen + 실제 ViewModel을 띄우는 공통 시험 틀. DAO만 메모리 Fake이고 Room·기기·사용자
 * 저장소에는 닿지 않는다. 장면마다 그림과 접근성 정보(문구·자리·활성 여부)를 build/reports/detail-chrome 에
 * 남겨, 구조를 바꿀 때 변경 전후 기록을 그대로 비교할 수 있게 한다.
 */
abstract class DetailScreenIntegrationHarness {
    @get:Rule val temp = TemporaryFolder()

    private val width = 390
    private val height = 844
    protected lateinit var root: View
    protected lateinit var vm: DetailViewModel
    protected lateinit var files: File
    protected var prepareFiles: (File) -> Unit = {}
    protected var prepareCard: (Postcard) -> Postcard = { it }
    protected var ready: () -> Boolean = { shows("배경 편집") && enabled("공유") }
    protected val daoCalls = mutableListOf<String>()
    /** DB 호출마다 먼저 불린다. 여기서 기다리면 그 쓰기가 붙잡힌다. */
    protected var onDao: (String) -> Unit = {}
    protected lateinit var controller: ActivityController<ComponentActivity>
    protected var navigatedBack = 0
    protected var step = 0

    protected fun windows(): List<View> = WindowInspector.getGlobalWindowViews().filter { it.isShown }

    protected fun nodes(view: View): List<SemanticsNode> {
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

    protected fun allNodes() = windows().flatMap(::nodes)
    protected fun text(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }.orEmpty()
    protected fun description(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()
    protected fun shows(label: String) = allNodes().any { text(it) == label || description(it) == label }

    protected fun tick(millis: Long = 100) {
        Snapshot.sendApplyNotifications()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))
        root.draw(Canvas(Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)))
    }

    protected fun await(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            tick()
            if (condition()) return
            Thread.sleep(5)
        }
        fail("대기 실패: $label / ${allNodes().map { description(it).ifEmpty { text(it) } }.filter { it.isNotEmpty() }.take(60)}")
    }

    /** 가장 위 창부터 찾아 누르고, 반응이 그려질 때까지 여섯 프레임을 그린다. */
    protected fun click(label: String) {
        press(label)
        repeat(6) { tick() }
    }

    /** [click]과 같지만 그리지 않는다. 한 프레임을 그리는 데 실제로 수백 ms가 걸려, 실제 시간 상한이 걸린 동작을 볼 때 쓴다. */
    protected fun press(label: String) {
        val node = windows().asReversed().asSequence()
            .mapNotNull { w -> nodes(w).firstOrNull { text(it) == label || description(it) == label } }
            .firstOrNull() ?: error("행동 없음: $label")
        val owner = generateSequence(node) { it.parent }.first { it.config.getOrNull(SemanticsActions.OnClick) != null }
        assertFalse("[$label] 꺼진 버튼", SemanticsProperties.Disabled in owner.config)
        assertTrue(owner.config.getOrNull(SemanticsActions.OnClick)!!.action!!.invoke())
    }

    protected fun enabled(label: String): Boolean {
        val node = allNodes().first { description(it) == label }
        val owner = generateSequence(node) { it.parent }.first { it.config.getOrNull(SemanticsActions.OnClick) != null }
        return SemanticsProperties.Disabled !in owner.config
    }

    @Suppress("UNCHECKED_CAST")
    protected fun <T : Any> force(field: String, value: T, ticks: Int = 6) {
        val flow = DetailViewModel::class.java.getDeclaredField(field).apply { isAccessible = true }.get(vm) as MutableStateFlow<T>
        flow.value = value
        repeat(ticks) { tick() }
    }

    protected val reports by lazy {
        File(if (File("src/main").exists()) "build" else "app/build", "reports/detail-chrome").apply { mkdirs() }
    }

    /** 지금 보이는 모든 창의 그림과 접근성 정보를 남긴다. */
    protected fun record(name: String) {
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
    protected fun <T> fake(type: Class<T>, block: (String) -> Any?): T =
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, m, _ -> block(m.name) } as T

    protected fun screen(start: Int, block: () -> Unit) {
        step = start
        RuntimeEnvironment.setQualifiers("w${width}dp-h${height}dp-mdpi")
        controller = Robolectric.buildActivity(ComponentActivity::class.java)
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
            val card = Postcard(id = 77, imagePath = photo.absolutePath, title = "검증용 엽서", layoutStyle = "POLAROID", capturedAt = 1_700_000_000_000L).let(prepareCard)
            val dao = fake(PostcardDao::class.java) {
                synchronized(daoCalls) { daoCalls += it }
                onDao(it)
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
            await("엽서 로드") { vm.postcard.value != null && ready() }
            repeat(5) { tick() }
            block()
        } finally {
            controller.pause().stop().destroy()
            exit.cancel()
            repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }
        }
    }
}
