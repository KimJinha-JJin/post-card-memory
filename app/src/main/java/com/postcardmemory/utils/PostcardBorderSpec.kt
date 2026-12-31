package com.postcardmemory.utils

/**
 * 178일차 게이트 C 확정 사양: 엽서 앞면 보더 6종(기준 2종 포함 총 8종),
 * 4단계 세공 강도, 재료별 19종 승인 배색과 저장 식별자 정규화 규칙.
 *
 * - 기존·신규 엽서의 기본 보더는 현행 흰선([DEFAULT_BORDER_STYLE])을 유지한다.
 * - 기본 세공 강도는 2단계 단정한([DEFAULT_BORDER_INTENSITY])이다.
 * - 과잉 표현(OVER)은 연구 자료로만 보존하며 정식 enum에 포함하지 않는다.
 */

const val DEFAULT_BORDER_STYLE = "CURRENT_WHITE"
const val DEFAULT_BORDER_TONE = "DEFAULT"
const val DEFAULT_BORDER_INTENSITY = "REGULAR"

enum class BorderToneUiKind {
    NONE,
    AIRMAIL_PAIR,
    INK_WELLS,
    BOTANICAL_DUET,
    PENCIL_TIPS,
    RISO_PLATES
}

data class PostcardBorderTone(
    val id: String,
    val label: String,
    /** null이면 배경 밝기에 맞춰 자동 잉크색을 계산한다(활판 '종이 맞춤'). */
    val primaryArgb: Long?,
    val secondaryArgb: Long?,
    /** 리소 2도 오버프린트(밝은 배경 기준) 사전 혼색값. */
    val overprintArgb: Long? = null
)

enum class PostcardBorderStyle(
    val label: String,
    val shortLabel: String,
    val supportsIntensity: Boolean,
    val toneUiKind: BorderToneUiKind,
    val tactileNote: String,
    val tones: List<PostcardBorderTone>
) {
    NONE(
        label = "보더 없음",
        shortLabel = "없음",
        supportsIntensity = false,
        toneUiKind = BorderToneUiKind.NONE,
        tactileNote = "테두리 없이 종이 바탕과 사진·글귀만 드러나요.",
        tones = emptyList()
    ),
    CURRENT_WHITE(
        label = "현행 흰선",
        shortLabel = "현행",
        supportsIntensity = false,
        toneUiKind = BorderToneUiKind.NONE,
        tactileNote = "기존 엽서의 기본 흰선 테두리를 그대로 유지해요.",
        tones = emptyList()
    ),
    BLIND_DEBOSS(
        label = "형압 코튼 프레임",
        shortLabel = "형압",
        supportsIntensity = true,
        toneUiKind = BorderToneUiKind.NONE,
        tactileNote = "무잉크 · 어떤 종이색에도 빛과 요철만으로 자동 반응해요.",
        tones = emptyList()
    ),
    AIRMAIL_RHYTHM(
        label = "에어메일 리듬",
        shortLabel = "에어메일",
        supportsIntensity = true,
        toneUiKind = BorderToneUiKind.AIRMAIL_PAIR,
        tactileNote = "45° 항공우편 2도 옵셋 인쇄 배색",
        tones = listOf(
            PostcardBorderTone("classic", "전통 적·남", 0xFFB33A32L, 0xFF30415FL),
            PostcardBorderTone("vintage", "빈티지 벽돌·청록", 0xFFA84B3CL, 0xFF345E5EL)
        )
    ),
    LETTERPRESS_RULE(
        label = "활판 이중 괘선",
        shortLabel = "활판",
        supportsIntensity = true,
        toneUiKind = BorderToneUiKind.INK_WELLS,
        tactileNote = "황동 괘선과 활판 잉크 배색",
        tones = listOf(
            PostcardBorderTone("auto", "종이 맞춤", null, null),
            PostcardBorderTone("ink", "먹", 0xFF2F2621L, 0xFF2F2621L),
            PostcardBorderTone("sepia", "세피아", 0xFF684834L, 0xFF684834L),
            PostcardBorderTone("navy", "감청", 0xFF2B3E5AL, 0xFF2B3E5AL),
            PostcardBorderTone("forest", "짙은 숲", 0xFF2E4E3EL, 0xFF2E4E3EL)
        )
    ),
    BOTANICAL_CORNER(
        label = "들꽃 모서리",
        shortLabel = "들꽃",
        supportsIntensity = true,
        toneUiKind = BorderToneUiKind.BOTANICAL_DUET,
        tactileNote = "2도 세필 식물 세밀화 배색",
        tones = listOf(
            PostcardBorderTone("meadow", "세이지 · 들꽃", 0xFF4E654BL, 0xFFC98752L),
            PostcardBorderTone("rose", "올리브 · 말린장미", 0xFF596348L, 0xFFBA6C6AL),
            PostcardBorderTone("sepia", "모노 세피아", 0xFF6A5240L, 0xFF9B7A5EL)
        )
    ),
    COLORED_PENCIL_FOUR(
        label = "색연필 네 변",
        shortLabel = "색연필",
        supportsIntensity = true,
        toneUiKind = BorderToneUiKind.PENCIL_TIPS,
        tactileNote = "4변 독립 필선 색연필 배색",
        tones = listOf(
            PostcardBorderTone("brick", "테라코타", 0xFFB5573EL, 0xFF7C6753L),
            PostcardBorderTone("indigo", "군청", 0xFF354C6EL, 0xFF8C7448L),
            PostcardBorderTone("pine", "솔잎", 0xFF3D634EL, 0xFF9E685AL),
            PostcardBorderTone("ochre", "황토 겨자", 0xFFB3802BL, 0xFF745B43L),
            PostcardBorderTone("graphite", "흑연 먹", 0xFF433B36L, 0xFF7E7266L)
        )
    ),
    RISO_OFFSET(
        label = "리소 2도 어긋남",
        shortLabel = "리소",
        supportsIntensity = true,
        toneUiKind = BorderToneUiKind.RISO_PLATES,
        tactileNote = "2도 공판 망점과 오버프린트 배색",
        tones = listOf(
            PostcardBorderTone("tealCoral", "틸 × 버밀리온", 0xFF3C9B8FL, 0xFFD44D44L, 0xFF2D3A3EL),
            PostcardBorderTone("mustardBlue", "선플라워 × 코발트", 0xFFE0A838L, 0xFF2D4E8FL, 0xFF3D482EL),
            PostcardBorderTone("sagePlum", "민트 × 플럼", 0xFF79B49BL, 0xFF7A3E5CL, 0xFF41323FL),
            PostcardBorderTone("apricotGreen", "살구 × 딥그린", 0xFFE59B6BL, 0xFF2E6B4FL, 0xFF3D4A35L)
        )
    );

    companion object {
        val craftStyles: List<PostcardBorderStyle> = entries.filter { it.supportsIntensity }
        val totalApprovedToneCount: Int = entries.sumOf { it.tones.size }
    }
}

enum class PostcardBorderIntensity(
    val label: String,
    val stepNumber: Int
) {
    LIGHT("담백한", 1),
    REGULAR("단정한", 2),
    FINE("섬세한", 3),
    INTRICATE("정교한", 4)
}

object PostcardBorderSpec {

    /**
     * 저장 문자열을 유효한 보더 종류로 해석한다.
     * 알 수 없는 값이나 과거 연구 문구의 별칭(CLASSIC_WHITE)은 안전하게 CURRENT_WHITE로 수렴한다.
     */
    fun resolveStyle(raw: String?): PostcardBorderStyle {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "CLASSIC_WHITE") {
            return PostcardBorderStyle.CURRENT_WHITE
        }
        return PostcardBorderStyle.entries.firstOrNull { it.name == trimmed }
            ?: PostcardBorderStyle.CURRENT_WHITE
    }

    /**
     * 저장 문자열을 4단계 세공 강도로 해석한다.
     * 알 수 없는 값이나 초기 3단계 연구 별칭(MEDIUM)은 기본값 REGULAR로 안전하게 수렴한다.
     */
    fun resolveIntensity(raw: String?): PostcardBorderIntensity {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "MEDIUM") {
            return PostcardBorderIntensity.REGULAR
        }
        return PostcardBorderIntensity.entries.firstOrNull { it.name == trimmed }
            ?: PostcardBorderIntensity.REGULAR
    }

    /**
     * 해당 보더 종류에 적용할 실제 배색 객체를 해석한다.
     * 배색이 없는 보더(NONE·CURRENT_WHITE·BLIND_DEBOSS)는 null을 반환한다.
     * DEFAULT 또는 다른 보더의 배색 ID가 들어오면 해당 보더의 기본(첫 번째) 배색을 사용한다.
     */
    fun resolveTone(style: PostcardBorderStyle, rawTone: String?): PostcardBorderTone? {
        val tones = style.tones
        if (tones.isEmpty()) return null
        val trimmed = rawTone?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == DEFAULT_BORDER_TONE) {
            return tones.first()
        }
        return tones.firstOrNull { it.id == trimmed } ?: tones.first()
    }

    /**
     * 보더 종류가 바뀔 때 저장할 borderTone 문자열을 정규화한다.
     * 새 보더에서 유효한 배색 ID면 유지하고, 아니면 DEFAULT로 초기화한다.
     */
    fun normalizeToneForStyle(style: PostcardBorderStyle, rawTone: String?): String {
        val trimmed = rawTone?.trim().orEmpty()
        if (style.tones.isEmpty() || trimmed.isEmpty() || trimmed == DEFAULT_BORDER_TONE) {
            return DEFAULT_BORDER_TONE
        }
        return if (style.tones.any { it.id == trimmed }) trimmed else DEFAULT_BORDER_TONE
    }
}
