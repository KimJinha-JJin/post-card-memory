package com.postcardmemory.ui.gallery

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 127일차: 미래 우체통 종이의 구조 고정(소스 텍스트 검사 — 실제 렌더링·탭 동작은 보장하지 않는다).
 * 진행률을 쓰지 않고, 기존 우체통 이동 콜백만 쓰고, 달력 종이·봉투·원형 소인을 재사용하며,
 * 기억 저울 아래 스크롤 안에서 늘 제 높이로 그린다.
 */
class GalleryFutureMailDioramaStructureTest {

    private fun read(name: String): String {
        val candidates = listOf(
            "src/main/java/com/postcardmemory/ui/gallery/$name",
            "app/src/main/java/com/postcardmemory/ui/gallery/$name"
        )
        return candidates.map(::File).firstOrNull(File::exists)?.readText()
            ?: error("$name 을 찾을 수 없음(cwd=${File(".").absolutePath})")
    }

    private val diorama by lazy { read("GalleryFutureMailDiorama.kt") }
    private val screen by lazy { read("GalleryScreen.kt") }
    private val viewModel by lazy { read("GalleryViewModel.kt") }

    @Test
    fun diorama_doesNotUseProgressPercent() {
        val code = diorama.lines().filterNot {
            val t = it.trimStart()
            t.startsWith("*") || t.startsWith("//") || t.startsWith("/*")
        }
        assertFalse(code.any { it.contains("progressPercent") })
    }

    @Test
    fun diorama_reusesCalendarPaperEnvelopeAndPostmark() {
        assertTrue(diorama.contains("R.drawable.visit_calendar_paper"))
        assertTrue(diorama.contains("R.drawable.visit_calendar_envelope_base"))
        assertTrue(diorama.contains("visitCalendarPaperEdgeOutline("))
        assertTrue(diorama.contains("drawVisitCalendarTape("))
        assertTrue(diorama.contains("VISIT_CALENDAR_PAPER_SHADOW_LAYERS"))
        assertTrue(diorama.contains("SealType.CIRCLE_POSTMARK"))
    }

    @Test
    fun diorama_isOneAccessibleButton() {
        assertTrue(diorama.contains("clearAndSetSemantics"))
        assertTrue(diorama.contains("role = Role.Button"))
        assertTrue(diorama.contains("onClick(label = \"미래 우체통 열기\")"))
    }

    @Test
    fun slot_reservesFullHeightWithoutHidingOrOwnScroll() {
        assertTrue(diorama.contains("Box(modifier = modifier.height(sheetHeight + topGap))"))
        assertFalse("종이를 숨기는 경로가 다시 생기면 안 됨", diorama.contains("return@Box"))
        assertFalse(diorama.contains("verticalScroll"))
    }

    @Test
    fun scalePage_preservesVisibleSlotAndUsesExistingMailboxNavigation() {
        val body = read("GalleryMemoryScalePage.kt")
        val scale = body.indexOf("MemoryScaleDrawing(")
        val slot = body.indexOf("GalleryFutureMailDioramaSlot(")
        assertTrue(scale >= 0 && slot > scale)
        assertTrue(body.contains("onOpenFutureMailbox = onOpenFutureMailbox"))
        assertTrue(body.contains("verticalScroll(rememberScrollState())"))
        assertTrue(diorama.contains("modifier.height(sheetHeight + topGap)"))
        assertTrue(body.contains("topGap = 8.dp"))
        assertEquals(1, Regex("""onOpenFutureMailbox = onNavigateToFutureMailbox""").findAll(screen).count())
    }

    @Test
    fun viewModel_buildsGroupsLikeMailboxAndStartsAsUnknown() {
        assertTrue(viewModel.contains("repository.getFutureMailPostcards()"))
        assertTrue(viewModel.contains("dayBoundaryTicks()"))
        assertTrue(viewModel.contains("buildFutureMailGroups("))
        assertTrue(viewModel.contains("val futureMailGroups: StateFlow<List<FutureMailGroup>?>"))
        assertTrue(viewModel.contains("initialValue = null"))
    }
}
