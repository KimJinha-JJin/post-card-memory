package com.postcardmemory.utils

import java.util.UUID

/**
 * 낙서 굵기 3단계. PostcardRenderSpec.LOGICAL_SIZE(2048) 기준 절대값이라
 * 미리보기·내보내기 등 실제 캔버스 크기가 달라도 같은 비율로 렌더된다.
 */
enum class DoodleStrokeWidth(val logicalWidth: Float) {
    THIN(16f),
    MEDIUM(30f),
    THICK(50f)
}

/**
 * 낙서 탭에서 선택 가능한 도구.
 *
 * ERASER는 획을 만들지 않고 기존 획을 지우기만 하므로 저장된 획의 tool로는
 * 쓰이지 않는다(역직렬화에서 PEN으로 되돌린다).
 *
 * 저장은 enum 이름(name)으로 하므로 선언 순서는 저장 형식과 무관하다. 하단 선택줄의
 * 작업대 배치 순서도 이 순서가 아니라 `DOODLE_STATIONERY_TOOLS`(ui.detail)가 정한다.
 *
 * 152일차: PENCIL·COLORED_PENCIL은 종이 결 반응형(목업 C안) 질감 획이다
 * ([DoodleGrainTexture]). 이 이름을 모르는 이전 버전 앱은 PEN으로 복원하므로
 * 좌표·색·굵기는 남지만, 그 상태로 다시 저장하면 도구 종류(질감)는 사라진다.
 */
enum class DoodleTool {
    PEN,
    HIGHLIGHTER,
    DOTTED,
    PENCIL,
    COLORED_PENCIL,
    ERASER
}

/** 종이 결 질감으로 그리는 도구인지. */
val DoodleTool.isGrainTextured: Boolean
    get() = this == DoodleTool.PENCIL || this == DoodleTool.COLORED_PENCIL

/**
 * 연필 흑연색(불투명 ARGB). 연필 획은 사용자가 고른 잉크 색 대신 이 값을 colorArgb에
 * 그대로 저장한다 — 렌더러는 저장된 색을 쓰고, 도구를 모르는 이전 버전 앱도 이 회색
 * 펜 선으로 보여 준다.
 */
const val PENCIL_GRAPHITE_ARGB: Long = 0xFF3B3F45L

/** 새 획에 저장할 색. 연필만 흑연색으로 고정하고, 고른 잉크 색 상태 자체는 바꾸지 않는다. */
fun doodleStrokeColorFor(tool: DoodleTool, selectedColorArgb: Long): Long =
    if (tool == DoodleTool.PENCIL) PENCIL_GRAPHITE_ARGB else selectedColorArgb

/**
 * 형광펜 알파(0~255). 사진·배경을 완전히 가리지 않을 만큼만 덮는다.
 * 저장하지 않고 렌더 시점에만 적용하므로, 이 값을 바꾸면 예전에 그린
 * 형광펜 획도 함께 새 농도로 보인다.
 */
const val HIGHLIGHTER_ALPHA = 96

/** 형광펜이 같은 굵기 단계의 펜보다 넓어 보이는 배율. */
const val HIGHLIGHTER_WIDTH_MULTIPLIER = 1.9f

/**
 * 151일차: 펜촉 각도(+18°)와 함께 형광펜 펜촉 크기를 82%로 줄인다. 1.9 배율에 곱해
 * renderWidth에 들어가므로 렌더러와 지우개 판정이 같이 따라간다. 저장값이 아니라
 * 렌더 상수라 예전 형광펜 획도 새 크기로 보인다.
 */
const val HIGHLIGHTER_NIB_SIZE_FACTOR = 0.82f

/**
 * 153일차: 점선은 같은 굵기 단계의 펜보다 가는 선(0.6배)으로 끊어 긋는다. 렌더 상수라
 * 저장값은 그대로이고 예전 점선 획도 새 굵기·대시로 보인다. renderWidth에 들어가므로
 * 지우개 판정도 같이 따라간다.
 */
const val DOTTED_WIDTH_FACTOR = 0.6f

/** 엽서 기준 정규화 좌표. (0,0)=좌상단, (1,1)=우하단. */
data class DoodlePoint(val x: Float, val y: Float)

data class DoodleStroke(
    val id: String = UUID.randomUUID().toString(),
    val points: List<DoodlePoint>,
    val colorArgb: Long,
    val width: DoodleStrokeWidth,
    val tool: DoodleTool = DoodleTool.PEN
)

/**
 * 도구 배율까지 반영한 실제 렌더 굵기(LOGICAL_SIZE 기준).
 *
 * 렌더러와 지우개 판정이 반드시 이 값 하나를 함께 써야 "보이는 굵기"와
 * "지워지는 굵기"가 어긋나지 않는다.
 */
val DoodleStroke.renderWidth: Float
    get() = when (tool) {
        DoodleTool.HIGHLIGHTER ->
            width.logicalWidth * HIGHLIGHTER_WIDTH_MULTIPLIER * HIGHLIGHTER_NIB_SIZE_FACTOR
        DoodleTool.DOTTED -> width.logicalWidth * DOTTED_WIDTH_FACTOR
        else -> width.logicalWidth
    }

private fun sanitizedNormalizedValue(value: Float): Float {
    if (value.isNaN() || value.isInfinite()) return 0.5f
    return value.coerceIn(0f, 1f)
}

/** 손상되거나 범위를 벗어난 좌표가 렌더를 중단시키지 않도록 항상 유효한 값으로 보정한다. */
fun sanitizedDoodlePoint(x: Float, y: Float): DoodlePoint =
    DoodlePoint(
        x = sanitizedNormalizedValue(x),
        y = sanitizedNormalizedValue(y)
    )

fun DoodleStroke.serialize(): String {
    val pointsEncoded =
        points.joinToString(";") { "${it.x},${it.y}" }

    return listOf(
        id,
        colorArgb.toString(),
        width.name,
        pointsEncoded,
        tool.name
    ).joinToString("\t")
}

/**
 * 저장된 tool 문자열을 도구로 되돌린다.
 *
 * 도구 필드는 낙서 기능보다 나중에 추가됐으므로, 필드가 없거나(4필드 구버전)
 * 비어 있거나 알 수 없는 값이어도 획을 버리지 않고 PEN으로 복원한다 —
 * 도구를 몰라도 좌표·색·굵기만 있으면 그 획을 그릴 수 있기 때문이다.
 * ERASER는 획으로 저장되지 않는 도구라 저장값으로 들어오면 PEN으로 본다.
 */
private fun parseStoredDoodleTool(raw: String?): DoodleTool {
    val parsed =
        DoodleTool.entries.firstOrNull { it.name == raw?.trim() }
            ?: return DoodleTool.PEN

    return if (parsed == DoodleTool.ERASER) DoodleTool.PEN else parsed
}

/**
 * 손상된 획은 예외를 던지지 않고 null을 반환한다(deserializePostcardSealItem,
 * deserializePhotoStickerItem과 동일한 정책). 점 목록 중 개별 좌표가 파싱되지
 * 않으면 그 점만 건너뛰고, 남은 점이 하나도 없으면 이 획 전체를 버린다.
 *
 * 다만 5번째 tool 필드는 예외다 — 도구를 몰라도 좌표·색·굵기만 있으면 그릴 수
 * 있으므로, 없거나 알 수 없는 값이면 획을 버리지 않고 PEN으로 복원한다
 * (parseStoredDoodleTool). 도구 필드가 없던 4필드 구버전 낙서도 그대로 열린다.
 */
fun deserializeDoodleStroke(line: String): DoodleStroke? {
    val p = line.split("\t")
    if (p.size < 4) return null

    return runCatching {
        val width =
            DoodleStrokeWidth.entries.firstOrNull { it.name == p[2] }
                ?: return null

        val points = p[3]
            .split(";")
            .filter { it.isNotBlank() }
            .mapNotNull { encoded ->
                val xy = encoded.split(",")
                if (xy.size != 2) return@mapNotNull null
                val x = xy[0].toFloatOrNull() ?: return@mapNotNull null
                val y = xy[1].toFloatOrNull() ?: return@mapNotNull null
                sanitizedDoodlePoint(x, y)
            }

        if (points.isEmpty()) return null

        DoodleStroke(
            id = p[0],
            points = points,
            colorArgb = p[1].toLong(),
            width = width,
            tool = parseStoredDoodleTool(p.getOrNull(4))
        )
    }.getOrNull()
}
