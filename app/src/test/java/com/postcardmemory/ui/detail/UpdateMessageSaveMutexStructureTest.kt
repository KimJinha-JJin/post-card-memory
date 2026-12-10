package com.postcardmemory.ui.detail

import com.postcardmemory.testsupport.readStructureTestSource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 57일차: 글귀 저장은 다른 style 저장과 같은 styleWriteMutex 문법을 써야 하고, 비동기 저장이
 * 끝난 뒤 호출 시점의 오래된 Postcard snapshot으로 화면을 덮으면 안 된다.
 * 158일차: 글귀·크기를 한 UPDATE로 쓰는 `saveMessage()`로 바뀌었고, 화면은 **쓰기에 성공한
 * 뒤에만** 바뀐다(낙관적 갱신 없음). 실제 동작은 LetterSaveViewModelTest가 검증하고,
 * 이 테스트는 production이 그 구조를 계속 쓰는지 소스 기준으로 감시한다.
 */
class UpdateMessageSaveMutexStructureTest {

    private val viewModelText: String by lazy {
        readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/DetailViewModel.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/DetailViewModel.kt"
            )
        )
    }

    private val saveMessageBody: String by lazy {
        val start = viewModelText.indexOf("fun saveMessage(")
        assertTrue("saveMessage() 선언을 찾지 못함", start >= 0)
        val end = viewModelText.indexOf("\n    fun ", start + 1)
        assertTrue("saveMessage() 다음 함수 경계를 찾지 못함", end > start)
        viewModelText.substring(start, end)
    }

    private val launchBlockStart: Int by
        lazy { saveMessageBody.indexOf("viewModelScope.launch") }

    @Test
    fun saveMessage_writesMessageAndScaleOnceInsideStyleWriteMutex() {
        val lock = saveMessageBody.indexOf("styleWriteMutex.withLock")
        val write = saveMessageBody.indexOf("repository.updatePostcardMessageAndScale(")
        assertTrue("다른 style 저장과 같은 mutex 안에서 써야 함", lock in 0 until write)
        assertTrue("Room 쓰기는 한 번뿐이어야 함", Regex("""repository\.""").findAll(saveMessageBody).count() == 1)
        assertFalse("글귀·크기를 따로 쓰는 옛 경로가 남으면 안 됨", viewModelText.contains("updatePostcardMessageTextScale"))
    }

    @Test
    fun saveMessage_changesScreenOnlyAfterSuccessfulWrite() {
        assertTrue("viewModelScope.launch 블록을 찾지 못함", launchBlockStart >= 0)
        assertFalse(
            "저장 전에 화면을 먼저 바꾸면 안 됨",
            Regex("""_postcard\.value\s*=[^=]""").containsMatchIn(saveMessageBody.substring(0, launchBlockStart))
        )
        val write = saveMessageBody.indexOf("repository.updatePostcardMessageAndScale(")
        val assigns = Regex("""_postcard\.value\s*=[^=]""").findAll(saveMessageBody).map { it.range.first }.toList()
        assertTrue("화면 갱신은 쓰기 뒤 한 번", assigns.size == 1 && assigns.single() > write)
        assertTrue(
            "실패 처리보다 앞(성공 경로)에서만 갱신",
            assigns.single() < saveMessageBody.indexOf("catch (exception: CancellationException)")
        )
    }

    @Test
    fun saveMessage_doesNotRewriteStaleFullSnapshotAfterAsyncSave() {
        assertTrue(
            "갱신은 그 순간의 최신 엽서(latest)에 글귀·크기 두 칸만 얹어야 함",
            Regex("""_postcard\.value = latest\.copy\(\s*message = newMessage,\s*messageTextScale = newScale\s*\)""")
                .containsMatchIn(saveMessageBody)
        )
    }
}
