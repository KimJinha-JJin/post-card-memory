package com.postcardmemory.ui

import android.content.ContextWrapper
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import com.postcardmemory.data.MemoryBookmark
import com.postcardmemory.data.MemoryBookmarkDao
import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardDao
import com.postcardmemory.data.PostcardRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.lang.reflect.Proxy
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList

/** 실제 ViewModel을 돌리는 시험 틀. DB 대역만 메모리에 있고 파일은 시험용 임시 폴더에만 쓴다. */
abstract class ScreenViewModelHarness {
    @get:Rule val temp = TemporaryFolder()

    /** null이면 아직 DB가 첫 값을 주지 않은 상태. */
    protected val rows = MutableStateFlow<List<Postcard>?>(emptyList())
    protected val marks = MutableStateFlow<List<MemoryBookmark>?>(emptyList())

    /** 갤러리에 필요한 조회 외의 DB 호출. 시험마다 바꿔 끼운다. */
    protected var onDao: (name: String, args: List<Any?>) -> Any? = { name, _ -> error("예상 밖 DB 호출: $name") }
    protected val daoCalls = CopyOnWriteArrayList<String>()

    protected val files: File by lazy { temp.newFolder("files") }
    protected val context by lazy {
        object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            override fun getFilesDir() = files
        }
    }

    protected val repository by lazy {
        PostcardRepository(proxy(PostcardDao::class.java) { name, args ->
            when (name) {
                // PostcardDao의 두 조회문과 같은 조건·순서.
                "getAllPostcards" -> rows.filterNotNull().map { all -> all.filter { it.futureMailState == "NONE" }.sortedByDescending { it.capturedAt } }
                "getFutureMailPostcards" -> rows.filterNotNull().map { all -> all.filter { it.futureMailState == "SENT" }.sortedBy { it.futureMailDeliverAt } }
                else -> { daoCalls += name; onDao(name, args) }
            }
        })
    }
    protected val bookmarkDao by lazy { proxy(MemoryBookmarkDao::class.java) { _, _ -> marks.filterNotNull() } }

    @Suppress("UNCHECKED_CAST")
    private fun <T> proxy(type: Class<T>, block: (String, List<Any?>) -> Any?): T =
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, m, args ->
            if (m.name == "toString") "Fake${type.simpleName}" else block(m.name, args?.toList().orEmpty())
        } as T

    private val watching = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store = ViewModelStore()

    /** 화면이 보고 있는 동안처럼 구독하고, 받은 값을 차례로 모은다. */
    protected fun <T> watch(flow: Flow<T>): List<T> {
        val seen = CopyOnWriteArrayList<T>()
        watching.launch { flow.collect { seen += it } }
        return seen
    }

    protected fun <T : ViewModel> owned(vm: T): T = vm.also { store.put("vm", it) }

    /** 화면을 완전히 떠난 것과 같다(viewModelScope 취소 + onCleared). */
    protected fun leaveScreen() = store.clear()

    protected fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10))

    protected fun await(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            settle()
            if (condition()) return
            Thread.sleep(2)
        }
        fail("대기 실패: $label")
    }

    @After fun closeScreen() { watching.cancel(); store.clear(); settle() }
}
