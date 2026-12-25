package com.postcardmemory.ui.futuremail

import android.app.Application
import com.postcardmemory.data.Postcard
import com.postcardmemory.ui.ScreenViewModelHarness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** 실제 [FutureMailboxViewModel]: 도착 묶음 조회와 개봉. 보내기는 상세 화면의 일이라 여기 없다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class FutureMailboxViewModelTest : ScreenViewModelHarness() {
    private val day = 86_400_000L
    private val now = System.currentTimeMillis()

    private fun sent(id: Long, inDays: Int) = Postcard(
        id = id, imagePath = "/none/$id.jpg", title = "엽서 $id", message = "글귀 $id", capturedAt = now - 10 * day,
        futureMailState = "SENT", futureMailDeliverAt = now + inDays * day
    )

    @Suppress("UNCHECKED_CAST")
    private fun openRows(args: List<Any?>) {
        val ids = args[0] as List<Long>
        rows.value = rows.value!!.map { if (it.id in ids) it.copy(futureMailState = "NONE", futureMailDeliverAt = null) else it }
    }

    private fun open() = owned(FutureMailboxViewModel(repository))

    @Test
    fun groups_showArrivedAndWaiting_andFollowNewLetters() {
        val home = Postcard(id = 9, imagePath = "/none/9.jpg", title = "갤러리 엽서")
        rows.value = listOf(home, sent(1, -1), sent(2, 3), sent(3, 3))
        val vm = open()
        watch(vm.groups)
        await("묶음") { vm.groups.value.size == 2 }
        val (arrived, waiting) = vm.groups.value
        assertTrue(arrived.arrived); assertEquals(100, arrived.progressPercent); assertEquals(listOf(1L), arrived.postcardIds)
        assertFalse(waiting.arrived); assertEquals(3L, waiting.daysLeft); assertEquals(listOf(2L, 3L), waiting.postcardIds)
        rows.value = rows.value!! + sent(4, 8)
        await("새로 보낸 엽서") { vm.groups.value.map { it.postcardIds } == listOf(listOf(1L), listOf(2L, 3L), listOf(4L)) }
        rows.value = listOf(home)
        await("빈 우체통") { vm.groups.value.isEmpty() }
    }

    @Test
    fun open_returnsOnlyThatGroup_keepingEveryOtherValue() {
        val before = listOf(sent(1, -1), sent(2, -1), sent(3, 3))
        rows.value = before
        onDao = { name, args -> assertEquals("openFutureMailGroup", name); openRows(args) }
        val vm = open()
        watch(vm.groups)
        val messages = watch(vm.openedMessages)
        await("묶음") { vm.groups.value.size == 2 }
        vm.openArrivedGroup(vm.groups.value.first())
        await("개봉") { messages.isNotEmpty() && vm.groups.value.size == 1 }
        assertEquals(listOf("엽서가 갤러리로 돌아왔어"), messages)
        assertEquals("묶음은 DB 호출 한 번으로 연다", listOf("openFutureMailGroup"), daoCalls)
        assertEquals(
            listOf(before[0].copy(futureMailState = "NONE", futureMailDeliverAt = null), before[1].copy(futureMailState = "NONE", futureMailDeliverAt = null), before[2]),
            rows.value
        )
    }

    @Test
    fun open_refusesLettersThatHaveNotArrived_andEmptyGroups() {
        rows.value = listOf(sent(1, 3), sent(2, -1))
        onDao = { _, args -> openRows(args) }
        val vm = open()
        watch(vm.groups)
        val messages = watch(vm.openedMessages)
        await("묶음") { vm.groups.value.size == 2 }
        val (arrived, waiting) = vm.groups.value
        vm.openArrivedGroup(waiting)
        vm.openArrivedGroup(arrived.copy(postcardIds = emptyList()))
        repeat(20) { settle(); Thread.sleep(2) }
        assertTrue(daoCalls.isEmpty()); assertTrue(messages.isEmpty())
        // 거절된 요청은 뒤이은 정상 개봉에도 섞여 들지 않는다.
        vm.openArrivedGroup(arrived)
        await("도착한 묶음만 열림") { messages.size == 1 && vm.groups.value == listOf(waiting) }
        assertEquals(1, daoCalls.size)
        assertEquals("SENT", rows.value!!.first { it.id == 1L }.futureMailState)
    }

    @Test
    fun open_tappedTwice_opensOnce() {
        rows.value = listOf(sent(1, -1))
        val gate = CountDownLatch(1)
        onDao = { _, args -> check(gate.await(20, TimeUnit.SECONDS)); openRows(args) }
        val vm = open()
        watch(vm.groups)
        val messages = watch(vm.openedMessages)
        await("묶음") { vm.groups.value.size == 1 }
        val group = vm.groups.value.single()
        vm.openArrivedGroup(group)
        await("DB에 닿음") { daoCalls.size == 1 }
        vm.openArrivedGroup(group); settle()
        gate.countDown()
        await("개봉") { messages.isNotEmpty() && vm.groups.value.isEmpty() }
        assertEquals(1, messages.size); assertEquals(1, daoCalls.size)
    }
}
