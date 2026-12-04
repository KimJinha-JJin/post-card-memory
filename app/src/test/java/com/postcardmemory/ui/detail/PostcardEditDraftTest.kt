package com.postcardmemory.ui.detail

import androidx.compose.ui.geometry.Offset
import com.postcardmemory.utils.DoodlePoint
import com.postcardmemory.utils.DoodleStroke
import com.postcardmemory.utils.DoodleStrokeWidth
import com.postcardmemory.utils.DoodleTool
import com.postcardmemory.utils.PENCIL_GRAPHITE_ARGB
import com.postcardmemory.utils.serialize as serializeDoodleStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PhotoStickerItem(과 사진 마스킹테이프)은 android.net.Uri를 직접 다루는데
 * 이 프로젝트엔 Robolectric이나 unitTests.returnDefaultValues 설정이
 * 없어 순수 JUnit에서 Uri 인스턴스 생성 자체가 실패한다. 그래서 아래
 * 테스트는 사진 스티커를 넣지 않고 메타데이터·손상 처리·revision 가드와
 * Uri 없는 요소별 직렬화 왕복을 다룬다. 도장(PostcardSealItem)은 Uri를 쓰지
 * 않는다 — 도장·낙서·텍스트 스티커·마스킹테이프·라벨을 함께 넣은 초안이
 * 실제 저장 경로(saveDraftAtomically → loadDraft)로 그대로 돌아오는지는
 * PostcardDraftStorageTest가 확인한다(98일차). 사진 스티커 한 줄의 직렬화
 * 왕복은 androidTest의 PhotoStickerEdgeStyleInstrumentedTest가 따로 다룬다.
 */
class PostcardEditDraftTest {

    private fun emptyDraft(
        postcardId: Long = 42L,
        revision: Long = 3L
    ) = PostcardEditDraft(
        postcardId = postcardId,
        createdAtMillis = 1_000L,
        updatedAtMillis = 2_000L,
        revision = revision,
        stickers = emptyList(),
        selectedStickerId = null,
        seals = emptyList(),
        selectedSealId = null
    )

    @Test
    fun serialize_thenParse_roundTripsMetadataWithEmptyLists() {
        val original = emptyDraft()

        val parsed = parsePostcardEditDraft(original.serialize())

        assertNotNull(parsed)
        assertEquals(original, parsed)
    }

    @Test
    fun serialize_thenParse_preservesPostcardIdAndRevision() {
        val original = emptyDraft(postcardId = 999L, revision = 17L)

        val parsed = parsePostcardEditDraft(original.serialize())

        assertNotNull(parsed)
        assertEquals(999L, parsed!!.postcardId)
        assertEquals(17L, parsed.revision)
    }

    @Test
    fun parsePostcardEditDraft_returnsNullForWrongHeader() {
        val text = "NOT_A_DRAFT_HEADER\n1\t1\t1\t1\t1\t~\t~\t0\t0"

        assertNull(parsePostcardEditDraft(text))
    }

    @Test
    fun parsePostcardEditDraft_returnsNullForTruncatedMetadata() {
        val text = "POSTCARD_DRAFT_V1\n1\t1\t1"

        assertNull(parsePostcardEditDraft(text))
    }

    @Test
    fun parsePostcardEditDraft_returnsNullForNonNumericField() {
        val text = "POSTCARD_DRAFT_V1\n1\tnot-a-long\t1\t1\t1\t~\t~\t0\t0"

        assertNull(parsePostcardEditDraft(text))
    }

    @Test
    fun parsePostcardEditDraft_returnsNullWhenDeclaredItemCountExceedsBodyLines() {
        // stickerCount=5 라고 선언했지만 실제로는 스티커 라인이 하나도 없음
        val text = "POSTCARD_DRAFT_V1\n1\t1\t1\t1\t1\t~\t~\t5\t0"

        assertNull(parsePostcardEditDraft(text))
    }

    @Test
    fun parsePostcardEditDraft_returnsNullForEmptyText() {
        assertNull(parsePostcardEditDraft(""))
    }

    @Test
    fun parsePostcardEditDraft_doesNotThrowOnGarbageInput() {
        val garbage = " random\tgarbage\nwith\nnewlines\t\t\t"

        // 예외를 던지지 않고 null을 반환하는지가 핵심
        val result = parsePostcardEditDraft(garbage)

        assertNull(result)
    }

    // ---- 낙서(DoodleStroke)는 Uri를 다루지 않으므로 사진 스티커와 달리 전체 왕복을 검증할 수 있다 ----

    private fun sampleDoodleStroke(id: String = "stroke-1") =
        DoodleStroke(
            id = id,
            points = listOf(
                DoodlePoint(0f, 0f),
                DoodlePoint(0.5f, 0.5f),
                DoodlePoint(1f, 1f)
            ),
            colorArgb = 0xFF252525L,
            width = DoodleStrokeWidth.THICK
        )

    @Test
    fun serialize_thenParse_roundTripsDoodleStrokes() {
        val original = emptyDraft().copy(
            doodleStrokes = listOf(sampleDoodleStroke("a"), sampleDoodleStroke("b"))
        )

        val parsed = parsePostcardEditDraft(original.serialize())

        assertNotNull(parsed)
        assertEquals(original, parsed)
    }

    @Test
    fun serialize_thenParse_roundTripsPencilAndColoredPencilStrokes() {
        // 152일차: 편집 초안에서도 새 도구 이름과 흑연색·흰색 색연필이 그대로 돌아온다.
        val original = emptyDraft().copy(
            doodleStrokes = listOf(
                sampleDoodleStroke("pen"),
                sampleDoodleStroke("pencil").copy(tool = DoodleTool.PENCIL, colorArgb = PENCIL_GRAPHITE_ARGB),
                sampleDoodleStroke("white").copy(tool = DoodleTool.COLORED_PENCIL, colorArgb = 0xFFFFFFFFL)
            )
        )

        val parsed = parsePostcardEditDraft(original.serialize())

        assertNotNull(parsed)
        assertEquals(original, parsed)
    }

    @Test
    fun serialize_thenParse_preservesDoodleAndStickerSealCountsTogether() {
        val original = emptyDraft().copy(
            doodleStrokes = listOf(sampleDoodleStroke())
        )

        val parsed = parsePostcardEditDraft(original.serialize())

        assertNotNull(parsed)
        assertEquals(1, parsed!!.doodleStrokes.size)
        assertTrue(parsed.stickers.isEmpty())
        assertTrue(parsed.seals.isEmpty())
    }

    @Test
    fun parsePostcardEditDraft_missingDoodleCountField_treatedAsNoDoodles() {
        // DRAFT_FORMAT_VERSION=1 시절(낙서 도입 전)에 저장된 초안: meta가 9개 필드뿐.
        val text = "POSTCARD_DRAFT_V1\n1\t1\t1\t1\t1\t~\t~\t0\t0"

        val parsed = parsePostcardEditDraft(text)

        assertNotNull(parsed)
        assertTrue(parsed!!.doodleStrokes.isEmpty())
    }

    @Test
    fun parsePostcardEditDraft_returnsNullWhenDeclaredDoodleCountExceedsBodyLines() {
        val text = "POSTCARD_DRAFT_V1\n1\t1\t1\t1\t1\t~\t~\t0\t0\t3"

        assertNull(parsePostcardEditDraft(text))
    }

    @Test
    fun parsePostcardEditDraft_skipsCorruptedDoodleLineButKeepsRest() {
        val goodStroke = sampleDoodleStroke("good")
        val text = listOf(
            "POSTCARD_DRAFT_V1",
            "1\t1\t1\t1\t1\t~\t~\t0\t0\t2",
            "corrupted-doodle-line",
            goodStroke.serializeDoodleStroke()
        ).joinToString("\n")

        val parsed = parsePostcardEditDraft(text)

        assertNotNull(parsed)
        assertEquals(listOf(goodStroke), parsed!!.doodleStrokes)
    }

    // ---- 텍스트 스티커도 Uri를 다루지 않으므로 낙서와 동일하게 전체 왕복을 검증할 수 있다 ----

    private fun sampleTextSticker(id: String = "text-1") =
        TextStickerItem(
            id = id,
            text = "( ˶ˆᗜˆ˵ )",
            offset = Offset(0.1f, 0.2f),
            scale = 1.2f,
            rotationDegrees = -10f,
            colorArgb = 0xFF334455L
        )

    @Test
    fun serialize_thenParse_roundTripsTextStickers() {
        val original = emptyDraft().copy(
            textStickers = listOf(sampleTextSticker("a"), sampleTextSticker("b")),
            selectedTextStickerId = "a"
        )

        val parsed = parsePostcardEditDraft(original.serialize())

        assertNotNull(parsed)
        assertEquals(original, parsed)
    }

    @Test
    fun parsePostcardEditDraft_missingTextStickerFields_treatedAsNoTextStickers() {
        // DRAFT_FORMAT_VERSION=2 시절(텍스트 스티커 도입 전)에 저장된 초안:
        // meta에 낙서 개수(9)까지만 있고 10~11번(텍스트 스티커 개수/선택 id)이 없다.
        val text = "POSTCARD_DRAFT_V1\n2\t1\t1\t1\t1\t~\t~\t0\t0\t0"

        val parsed = parsePostcardEditDraft(text)

        assertNotNull(parsed)
        assertTrue(parsed!!.textStickers.isEmpty())
        assertNull(parsed.selectedTextStickerId)
    }

    @Test
    fun parsePostcardEditDraft_returnsNullWhenDeclaredTextStickerCountExceedsBodyLines() {
        val text = "POSTCARD_DRAFT_V1\n3\t1\t1\t1\t1\t~\t~\t0\t0\t0\t3\t~"

        assertNull(parsePostcardEditDraft(text))
    }

    @Test
    fun parsePostcardEditDraft_skipsCorruptedTextStickerLineButKeepsRest() {
        val goodSticker = sampleTextSticker("good")
        val text = listOf(
            "POSTCARD_DRAFT_V1",
            "3\t1\t1\t1\t1\t~\t~\t0\t0\t0\t2\t~",
            "corrupted\tline",
            goodSticker.serialize()
        ).joinToString("\n")

        val parsed = parsePostcardEditDraft(text)

        assertNotNull(parsed)
        assertEquals(listOf(goodSticker), parsed!!.textStickers)
    }

    // ---- 마스킹테이프도 Uri를 다루지 않으므로 낙서·텍스트 스티커와 동일하게 전체 왕복을 검증할 수 있다 ----

    private fun sampleMaskingTape(id: String = "tape-1") =
        MaskingTapeItem(
            id = id,
            style = MaskingTapeStyle.LAVENDER_DOT,
            offset = Offset(0.3f, -0.1f),
            scale = 0.9f,
            rotationDegrees = 8f
        )

    @Test
    fun serialize_thenParse_roundTripsMaskingTapes() {
        val original = emptyDraft().copy(
            maskingTapes = listOf(sampleMaskingTape("a"), sampleMaskingTape("b")),
            selectedMaskingTapeId = "a"
        )

        val parsed = parsePostcardEditDraft(original.serialize())

        assertNotNull(parsed)
        assertEquals(original, parsed)
    }

    @Test
    fun parsePostcardEditDraft_missingMaskingTapeFields_treatedAsNoMaskingTapes() {
        // DRAFT_FORMAT_VERSION=3 시절(마스킹테이프 도입 전)에 저장된 초안: meta에
        // 텍스트 스티커 필드(11)까지만 있고 12~13번(마스킹테이프 개수/선택 id)이 없다.
        val text = "POSTCARD_DRAFT_V1\n3\t1\t1\t1\t1\t~\t~\t0\t0\t0\t0\t~"

        val parsed = parsePostcardEditDraft(text)

        assertNotNull(parsed)
        assertTrue(parsed!!.maskingTapes.isEmpty())
        assertNull(parsed.selectedMaskingTapeId)
    }

    @Test
    fun parsePostcardEditDraft_returnsNullWhenDeclaredMaskingTapeCountExceedsBodyLines() {
        val text = "POSTCARD_DRAFT_V1\n4\t1\t1\t1\t1\t~\t~\t0\t0\t0\t0\t~\t3\t~"

        assertNull(parsePostcardEditDraft(text))
    }

    @Test
    fun parsePostcardEditDraft_skipsCorruptedMaskingTapeLineButKeepsRest() {
        val goodTape = sampleMaskingTape("good")
        val text = listOf(
            "POSTCARD_DRAFT_V1",
            "4\t1\t1\t1\t1\t~\t~\t0\t0\t0\t0\t~\t2\t~",
            "corrupted\tline",
            goodTape.serialize()
        ).joinToString("\n")

        val parsed = parsePostcardEditDraft(text)

        assertNotNull(parsed)
        assertEquals(listOf(goodTape), parsed!!.maskingTapes)
    }

    // ---- 라벨 스티커도 Uri를 다루지 않으므로 전체 왕복을 검증할 수 있다 ----

    private fun sampleLabelSticker(id: String = "label-1") =
        LabelStickerItem(
            id = id,
            text = "SUMMER 2026",
            style = LabelTapeStyle.RED,
            offset = Offset(0.4f, -0.2f),
            scale = 1f,
            rotationDegrees = -6f
        )

    private fun sampleCustomLabelSticker(id: String = "label-custom") =
        LabelStickerItem(
            id = id,
            text = "민트 라벨",
            style = LabelTapeStyle.CUSTOM,
            offset = Offset(-3.5f, 44f),
            scale = 1f,
            rotationDegrees = 12f,
            customTapeColorArgb = 0xFF7FD4C1L
        )

    @Test
    fun serialize_thenParse_roundTripsLabelStickers() {
        val original = emptyDraft().copy(
            labelStickers = listOf(
                sampleLabelSticker("a"),
                sampleCustomLabelSticker("b")
            ),
            selectedLabelStickerId = "a"
        )

        val parsed = parsePostcardEditDraft(original.serialize())

        assertNotNull(parsed)
        assertEquals(original, parsed)
    }

    @Test
    fun parsePostcardEditDraft_missingLabelStickerFields_treatedAsNoLabelStickers() {
        // DRAFT_FORMAT_VERSION=4 시절(라벨 스티커 도입 전)에 저장된 초안: meta에
        // 마스킹테이프 필드(13)까지만 있고 14~15번(라벨 개수/선택 id)이 없다.
        val text = "POSTCARD_DRAFT_V1\n4\t1\t1\t1\t1\t~\t~\t0\t0\t0\t0\t~\t0\t~"

        val parsed = parsePostcardEditDraft(text)

        assertNotNull(parsed)
        assertTrue(parsed!!.labelStickers.isEmpty())
        assertNull(parsed.selectedLabelStickerId)
    }

    @Test
    fun parsePostcardEditDraft_returnsNullWhenDeclaredLabelStickerCountExceedsBodyLines() {
        val text = "POSTCARD_DRAFT_V1\n5\t1\t1\t1\t1\t~\t~\t0\t0\t0\t0\t~\t0\t~\t3\t~"

        assertNull(parsePostcardEditDraft(text))
    }

    @Test
    fun parsePostcardEditDraft_skipsCorruptedLabelStickerLineButKeepsRest() {
        val goodLabel = sampleLabelSticker("good")
        val text = listOf(
            "POSTCARD_DRAFT_V1",
            "5\t1\t1\t1\t1\t~\t~\t0\t0\t0\t0\t~\t0\t~\t2\t~",
            "corrupted\tline",
            goodLabel.serialize()
        ).joinToString("\n")

        val parsed = parsePostcardEditDraft(text)

        assertNotNull(parsed)
        assertEquals(listOf(goodLabel), parsed!!.labelStickers)
    }

    /**
     * 마스킹테이프와 라벨이 함께 들어 있을 때, 라벨 라인이 마스킹테이프
     * 라인 뒤에서부터 잘려 나오는지 확인한다 — 두 목록의 offset 계산이
     * 어긋나면 서로의 라인을 잘못 파싱해 조용히 유실된다.
     */
    @Test
    fun serialize_thenParse_roundTripsMaskingTapesAndLabelStickersTogether() {
        val original = emptyDraft().copy(
            maskingTapes = listOf(sampleMaskingTape("tape-a"), sampleMaskingTape("tape-b")),
            selectedMaskingTapeId = "tape-b",
            labelStickers = listOf(sampleLabelSticker("label-a")),
            selectedLabelStickerId = "label-a"
        )

        val parsed = parsePostcardEditDraft(original.serialize())

        assertNotNull(parsed)
        assertEquals(original, parsed)
    }

    @Test
    fun shouldPersistDraftRevision_allowsNewerOrEqualRevision() {
        assertTrue(shouldPersistDraftRevision(candidateRevision = 5L, latestPersistedRevision = 4L))
        assertTrue(shouldPersistDraftRevision(candidateRevision = 5L, latestPersistedRevision = 5L))
    }

    @Test
    fun shouldPersistDraftRevision_rejectsStaleRevision() {
        // 오래된 저장 요청(revision 3)이 이미 반영된 최신 상태(revision 7)를 덮으면 안 된다.
        assertFalse(shouldPersistDraftRevision(candidateRevision = 3L, latestPersistedRevision = 7L))
    }

    @Test
    fun shouldPersistDraftRevision_confirmedSaveClearCannotBeResurrectedByStaleAutosave() {
        // saveEditsAndClearDraft가 삭제 시점에 revision을 올려두면(latest=10),
        // 그보다 먼저 예약됐던 자동저장(candidate=6)은 더 이상 반영되면 안 된다.
        val latestAfterClear = 10L
        val staleAutosaveCandidate = 6L

        assertFalse(
            shouldPersistDraftRevision(
                candidateRevision = staleAutosaveCandidate,
                latestPersistedRevision = latestAfterClear
            )
        )
    }
}
