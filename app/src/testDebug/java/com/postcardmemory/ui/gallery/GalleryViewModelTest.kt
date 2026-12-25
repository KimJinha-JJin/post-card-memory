package com.postcardmemory.ui.gallery

import android.app.Application
import com.postcardmemory.data.MemoryBookmark
import com.postcardmemory.data.MemoryBookmarkRepository
import com.postcardmemory.data.Postcard
import com.postcardmemory.ui.ScreenViewModelHarness
import com.postcardmemory.utils.PostcardDeletionManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** 실제 [GalleryViewModel]: 목록 갱신·책갈피·우체통 묶음·여러 장 삭제. 검색·정렬은 화면 쪽 함수라 여기 없다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class GalleryViewModelTest : ScreenViewModelHarness() {
    private fun open() = owned(
        GalleryViewModel(repository, PostcardDeletionManager(context, repository), MemoryBookmarkRepository(bookmarkDao))
    )

    private fun card(id: Long, at: Long = id): Postcard {
        val photo = File(files, "postcards/$id.jpg").apply { parentFile!!.mkdirs(); writeText("사진 $id") }
        return Postcard(id = id, imagePath = photo.absolutePath, title = "엽서 $id", capturedAt = at)
    }

    private fun photoOf(id: Long) = File(files, "postcards/$id.jpg")

    private fun deleteRow(args: List<Any?>) { rows.value = rows.value!!.filterNot { it.id == args[0] } }

    @Test
    fun list_followsTheDatabase_newestFirst_withoutSentPostcards() {
        rows.value = null
        val vm = open()
        watch(vm.postcards)
        settle()
        assertEquals("DB가 답하기 전", emptyList<Postcard>(), vm.postcards.value)
        rows.value = listOf(card(1), card(3), card(2).copy(futureMailState = "SENT", futureMailDeliverAt = 9L))
        await("목록") { vm.postcards.value.map { it.id } == listOf(3L, 1L) }
        rows.value = rows.value!!.map { if (it.id == 1L) it.copy(title = "바꾼 제목") else it } + card(9)
        await("추가·수정 반영") { vm.postcards.value.map { it.id } == listOf(9L, 3L, 1L) && vm.postcards.value.last().title == "바꾼 제목" }
    }

    @Test
    fun bookmarks_waitForTheDatabase_andKeepUnknownFormatsAsMarkedOnly() {
        marks.value = null
        val vm = open()
        watch(vm.bookmarks)
        settle()
        assertNull("첫 값 전은 '없음'이 아니라 '아직 모름'", vm.bookmarks.value)
        val known = MemoryBookmark.from(1, com.postcardmemory.data.BookmarkDesign())
        marks.value = listOf(known, known.copy(postcardId = 2, formatVersion = 99))
        await("책갈피") { vm.bookmarks.value?.keys == setOf(1L, 2L) }
        assertEquals(com.postcardmemory.data.BookmarkDesign(), vm.bookmarks.value!![1L])
        assertNull("모르는 형식은 표시만 남긴다", vm.bookmarks.value!![2L])
        marks.value = emptyList()
        await("모두 떼면 빈 값") { vm.bookmarks.value == emptyMap<Long, Any>() }
    }

    @Test
    fun futureMail_isUnknownUntilLoaded_thenGroupsByArrivalDay() {
        rows.value = null
        val vm = open()
        watch(vm.futureMailGroups)
        settle()
        assertNull(vm.futureMailGroups.value)
        val now = System.currentTimeMillis()
        val later = now + 5 * 86_400_000L
        rows.value = listOf(
            card(1, now - 86_400_000L).copy(futureMailState = "SENT", futureMailDeliverAt = later),
            card(2, now - 86_400_000L).copy(futureMailState = "SENT", futureMailDeliverAt = later),
            card(3, now)
        )
        await("묶음") { vm.futureMailGroups.value?.size == 1 }
        val group = vm.futureMailGroups.value!!.single()
        assertEquals(listOf(1L, 2L), group.postcardIds)
        assertFalse(group.arrived)
    }

    @Test
    fun delete_removesOnlyTheChosenCardsAndTheirPhotos() {
        rows.value = listOf(card(1), card(2), card(3))
        onDao = { name, args -> assertEquals("deletePostcardById", name); deleteRow(args) }
        val vm = open()
        watch(vm.postcards)
        val messages = watch(vm.deletionMessages)
        await("목록") { vm.postcards.value.size == 3 }
        vm.deletePostcards(setOf(1, 3))
        await("결과") { messages.isNotEmpty() && vm.postcards.value.size == 1 }
        assertEquals(listOf("엽서 2장을 삭제했어."), messages)
        assertFalse(photoOf(1).exists()); assertFalse(photoOf(3).exists())
        assertEquals("고르지 않은 엽서의 사진은 그대로", "사진 2", photoOf(2).readText())
    }

    @Test
    fun delete_whenOneRowFails_keepsThatCardsPhoto_andAllowsRetry() {
        rows.value = listOf(card(1), card(2))
        var broken = true
        onDao = { _, args -> if (args[0] == 2L && broken) throw IllegalStateException("DB 잠김") else deleteRow(args) }
        val vm = open()
        watch(vm.postcards)
        val messages = watch(vm.deletionMessages)
        await("목록") { vm.postcards.value.size == 2 }
        vm.deletePostcards(setOf(1, 2))
        await("부분 실패") { messages.size == 1 && vm.postcards.value.size == 1 }
        assertEquals("1장 삭제했고, 1장은 삭제하지 못했어.", messages.last())
        assertTrue("DB에 남은 엽서의 사진은 지우지 않는다", photoOf(2).exists())

        // 알림 직후에 삭제 중 표시가 풀리므로, 다음 요청이 받아들여질 때까지 다시 누른다.
        await("전체 실패") { if (daoCalls.size == 2) vm.deletePostcards(setOf(2)); messages.size == 2 }
        assertEquals("삭제하지 못했어. 다시 시도해줘.", messages.last())
        assertTrue(photoOf(2).exists())

        broken = false
        await("실패 뒤 다시 시도") { vm.deletePostcards(setOf(2)); vm.postcards.value.isEmpty() && !photoOf(2).exists() }
    }

    @Test
    fun delete_ignoresEmptySelection_andASecondRequestWhileBusy() {
        rows.value = listOf(card(1), card(2))
        val gate = CountDownLatch(1)
        onDao = { _, args -> check(gate.await(20, TimeUnit.SECONDS)); deleteRow(args) }
        val vm = open()
        watch(vm.postcards)
        val messages = watch(vm.deletionMessages)
        await("목록") { vm.postcards.value.size == 2 }
        vm.deletePostcards(emptySet()); settle()
        assertTrue(daoCalls.isEmpty())
        vm.deletePostcards(setOf(1))
        await("첫 삭제가 DB에 닿음") { daoCalls.size == 1 }
        vm.deletePostcards(setOf(2)); settle()
        gate.countDown()
        await("끝남") { messages.isNotEmpty() }
        assertEquals(listOf("엽서 1장을 삭제했어."), messages)
        assertEquals(1, daoCalls.size)
        assertTrue(photoOf(2).exists())
    }
}
