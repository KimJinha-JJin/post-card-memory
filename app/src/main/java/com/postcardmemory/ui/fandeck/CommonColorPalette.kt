package com.postcardmemory.ui.fandeck

/*
 * 160일차 확정 공통 색 견본집(팬덱). 사용자가 HTML 목업(docs/ai/mockups/day160-color-fandeck)을
 * 폰으로 직접 조작하고 확정한 200색·35장 구성을 그대로 옮겼다. 값·장 소속·순서를 바꾸지 않는다
 * (테스트가 목업에서 뽑은 src/test/resources/fandeck_palette_day160.tsv와 한 칸씩 대조한다).
 *
 * 모든 색 선택 기능(배경·낙서·테이프 바탕/무늬·도장·라벨·글씨 테두리)이 이 견본집 하나를 같이 쓴다.
 * 견본은 추천이지 제한이 아니다 — 견본 밖 색은 자유색 창으로 고르고, 기존 저장색은 근사색으로 바꾸지 않는다.
 */

/** 견본 한 칸. [argb]는 불투명(0xFF) sRGB 그대로다. */
data class FanDeckSwatch(val name: String, val argb: Long)

/** 견본지 한 장. 장 안은 밝은 색이 바깥 끝(인덱스 0) → 회전축 쪽으로 어두워진다. */
data class FanDeckStrip(val name: String, val swatches: List<FanDeckSwatch>)

private fun s(name: String, rgb: Long) = FanDeckSwatch(name, 0xFF000000L or rgb)

/** 확정 공통 견본집 35장(200색). 색상환 순서: 무채 → 종이 → 갈색 → 빨강 … 자주·분홍. */
val COMMON_FAN_DECK_STRIPS: List<FanDeckStrip> = listOf(
    FanDeckStrip(
        "밝은 무채",
        listOf(
            s("흰색", 0xFFFFFFL),
            s("백지", 0xFFFBF7L),
            s("연회색", 0xE4E4E4L),
            s("연회색", 0xDADADAL),
            s("연한 쿨 회색", 0xB7BDC4L),
            s("회색", 0xA8A8A8L)
        )
    ),
    FanDeckStrip(
        "중간 무채",
        listOf(
            s("웜 회색", 0xA39B90L),
            s("중간 회색", 0x9A9A96L),
            s("쿨 회색", 0x8E969EL),
            s("중간 회색", 0x8A8A8AL),
            s("회색", 0x757B81L),
            s("회색", 0x68625CL)
        )
    ),
    FanDeckStrip(
        "짙은 무채",
        listOf(
            s("회흑", 0x4A4A48L),
            s("차콜", 0x3A3A3AL),
            s("블랙", 0x262626L),
            s("검정", 0x252525L)
        )
    ),
    FanDeckStrip(
        "밝은 종이",
        listOf(
            s("미색", 0xF8F1E3L),
            s("연노랑", 0xFFF1C7L),
            s("화이트", 0xF1EDE2L),
            s("테이프 바탕 기본", 0xF4ECDEL)
        )
    ),
    FanDeckStrip(
        "짙은 종이",
        listOf(
            s("살구", 0xFFE8D6L),
            s("미색", 0xF3EAD6L),
            s("따뜻한 아이보리", 0xF2E4C4L),
            s("바랜 종이", 0xE9DCC2L)
        )
    ),
    FanDeckStrip(
        "밝은 갈색·크라프트",
        listOf(
            s("갱지", 0xDCCCA8L),
            s("살구", 0xF2B98FL),
            s("홍차 얼룩", 0xD2B994L),
            s("크라프트", 0xC39B6EL),
            s("골판지", 0xA98158L),
            s("짙은 크라프트", 0x8A6646L)
        )
    ),
    FanDeckStrip(
        "짙은 갈색·크라프트",
        listOf(
            s("세피아", 0x704E38L),
            s("브라운", 0x6B4A32L),
            s("초콜릿", 0x5A3A22L),
            s("고동", 0x4A3426L),
            s("짙은 갈색·크라프트", 0x3A2A17L)
        )
    ),
    FanDeckStrip(
        "밝은 빨강",
        listOf(
            s("연분홍", 0xFFE8E8L),
            s("연분홍", 0xF6D3D3L),
            s("연한 다홍", 0xF4B8B0L),
            s("산호", 0xFFA08CL),
            s("선명한 빨강", 0xEE7563L)
        )
    ),
    FanDeckStrip(
        "중간 빨강",
        listOf(
            s("토마토", 0xE5533DL),
            s("차분한 빨강", 0xBB6D6DL),
            s("차분한 빨강", 0xD15B60L),
            s("선명 빨강", 0xD8322CL),
            s("주색", 0xC9402EL)
        )
    ),
    FanDeckStrip(
        "짙은 빨강",
        listOf(
            s("진한 빨강", 0xC8372DL),
            s("우체통 빨강", 0xB33A32L),
            s("레드", 0xA8362BL),
            s("체리", 0x9E1B2EL),
            s("짙은 빨강", 0x4C1D17L)
        )
    ),
    FanDeckStrip(
        "밝은 주황",
        listOf(
            s("살구 파스텔", 0xFFD0A8L),
            s("주황", 0xF6A14BL),
            s("귤", 0xF08A24L),
            s("차분한 주황", 0xD6895DL),
            s("오렌지", 0xD9682BL)
        )
    ),
    FanDeckStrip(
        "짙은 주황",
        listOf(
            s("주황", 0xC8692DL),
            s("테라코타", 0xB5532EL),
            s("번트 오렌지", 0x8E3F1CL),
            s("적갈", 0x7A3B22L)
        )
    ),
    FanDeckStrip(
        "밝은 노랑",
        listOf(
            s("연노랑", 0xF6E7A9L),
            s("노랑", 0xFFE566L),
            s("크림", 0xF2DFA6L),
            s("개나리", 0xFFD21FL),
            s("노랑", 0xF4D23CL),
            s("옐로", 0xE3BE33L)
        )
    ),
    FanDeckStrip(
        "짙은 노랑",
        listOf(
            s("노랑", 0xE0B43AL),
            s("겨자", 0xD3B262L),
            s("선명한 노랑", 0xAFA041L),
            s("황토", 0xB8862BL),
            s("오커", 0xA67C1AL),
            s("금갈색 무늬 기본", 0x8C5F00L)
        )
    ),
    FanDeckStrip(
        "밝은 연두",
        listOf(
            s("연두", 0xE9F4D8L),
            s("레몬 파스텔", 0xF4F58AL),
            s("연두 파스텔", 0xC8F59AL),
            s("레몬", 0xE6E84AL),
            s("연두", 0x9BDB5AL),
            s("세이지", 0xA9C49AL)
        )
    ),
    FanDeckStrip(
        "중간 연두",
        listOf(
            s("차분한 연두", 0x9DC76FL),
            s("세이지", 0xAEBB9FL),
            s("차분한 연두", 0x99A576L),
            s("라임", 0x7DAF3AL),
            s("차분한 연두", 0x7F8E4FL),
            s("진연두", 0x5E8C2AL)
        )
    ),
    FanDeckStrip(
        "짙은 연두",
        listOf(
            s("선명한 연두", 0x72732BL),
            s("올리브", 0x66653AL),
            s("올리브 그린", 0x556B2FL),
            s("선명한 연두", 0x2F6721L)
        )
    ),
    FanDeckStrip(
        "밝은 초록",
        listOf(
            s("연초록", 0xBFE3C6L),
            s("연한 초록", 0xAAE39EL),
            s("선명한 초록", 0x48B869L),
            s("중간 초록", 0x6FAF84L),
            s("에메랄드", 0x2E9E6AL),
            s("차분한 초록", 0x637466L),
            s("선명한 초록", 0x3C812CL)
        )
    ),
    FanDeckStrip(
        "짙은 초록",
        listOf(
            s("초록", 0x3E7A4EL),
            s("그린", 0x2C6B4EL),
            s("진녹", 0x2E5E48L),
            s("짙은 녹", 0x365C4AL),
            s("짙은 녹색", 0x2F4A3AL),
            s("숲", 0x1F4D33L),
            s("짙은 초록", 0x1D3518L)
        )
    ),
    FanDeckStrip(
        "밝은 청록",
        listOf(
            s("민트", 0xDDF5EEL),
            s("민트", 0x8FFFDAL),
            s("연민트", 0xCDEBDFL),
            s("연청록", 0xB8E6E3L),
            s("민트", 0x5ED6B0L),
            s("차분한 청록", 0x76C6D4L)
        )
    ),
    FanDeckStrip(
        "짙은 청록",
        listOf(
            s("흐린 청록", 0x8DB7B1L),
            s("민트", 0x5DB79EL),
            s("터쿼이즈", 0x2BB3B1L),
            s("차분한 청록", 0x569488L),
            s("청록", 0x1E847FL),
            s("짙은 청록", 0x0F5C5CL)
        )
    ),
    FanDeckStrip(
        "밝은 파랑",
        listOf(
            s("하늘", 0xDDEFFFL),
            s("하늘", 0xCFE2F3L),
            s("하늘", 0xAAD4FFL),
            s("하늘", 0x6CBDF2L),
            s("먼지 하늘", 0x9DB3CCL),
            s("하늘 무늬", 0x7FB2D9L)
        )
    ),
    FanDeckStrip(
        "중간 파랑",
        listOf(
            s("하늘", 0x6FA6D6L),
            s("차분한 파랑", 0x7BA6B5L),
            s("세룰리안", 0x2A9FD8L),
            s("스카이", 0x3E8FC6L),
            s("차분한 파랑", 0x678BA5L),
            s("파랑", 0x3C6FA8L)
        )
    ),
    FanDeckStrip(
        "짙은 파랑",
        listOf(
            s("회청", 0x56677AL),
            s("스탬프 파랑", 0x2F5C8FL),
            s("차분한 파랑", 0x425B6DL),
            s("블루", 0x21507CL)
        )
    ),
    FanDeckStrip(
        "밝은 남색",
        listOf(
            s("선명한 남색", 0x8F94ECL),
            s("선명한 남색", 0x7576E8L),
            s("선명한 남색", 0x4783E7L),
            s("선명한 남색", 0x5F5DCEL),
            s("코발트", 0x2E5BD8L),
            s("울트라마린", 0x3F48CCL)
        )
    ),
    FanDeckStrip(
        "짙은 남색",
        listOf(
            s("선명한 남색", 0x1F53AAL),
            s("인디고", 0x3A3F8FL),
            s("남색", 0x30415FL),
            s("남색지", 0x2C3A55L),
            s("짙은 남색", 0x192468L),
            s("미드나잇", 0x1E2A44L)
        )
    ),
    FanDeckStrip(
        "보라 1/4",
        listOf(
            s("라벤더", 0xF3E1FFL),
            s("연보라", 0xE8E4FFL),
            s("연라벤더", 0xDCD6F2L),
            s("라벤더", 0xD9C7F5L),
            s("차분한 보라", 0xC9A8E3L),
            s("라벤더", 0xB59BF2L),
            s("먼지 라벤더", 0xAFA5C8L)
        )
    ),
    FanDeckStrip(
        "보라 2/4",
        listOf(
            s("선명한 보라", 0xAD87ECL),
            s("선명한 보라", 0xCC77DFL),
            s("라벤더", 0x9A8CC4L),
            s("차분한 보라", 0x917DA0L),
            s("차분한 보라", 0xB25EC5L),
            s("선명한 보라", 0x9769DCL),
            s("차분한 보라", 0x9B72B8L)
        )
    ),
    FanDeckStrip(
        "보라 3/4",
        listOf(
            s("바이올렛", 0x7B4FD6L),
            s("선명한 보라", 0x8D4BB7L),
            s("차분한 보라", 0x895A94L),
            s("차분한 보라", 0x7C6582L),
            s("차분한 보라", 0x6E62AAL),
            s("보라", 0x6A4A8CL),
            s("선명한 보라", 0x5B3EAEL)
        )
    ),
    FanDeckStrip(
        "보라 4/4",
        listOf(
            s("선명한 보라", 0x75329DL),
            s("스탬프 보라", 0x5B4A8BL),
            s("퍼플", 0x5B3F8CL),
            s("짙은 보라", 0x5B2B66L),
            s("진보라", 0x3E2A66L),
            s("먹", 0x2E2638L)
        )
    ),
    FanDeckStrip(
        "자주·분홍 1/5",
        listOf(
            s("분홍", 0xFFE2F2L),
            s("연분홍 진하게", 0xF7C6D9L),
            s("분홍", 0xFFB3E1L),
            s("차분한 자주·분홍", 0xE599DEL),
            s("연분홍 무늬", 0xE89AAEL),
            s("장미 먼지", 0xC99FA3L),
            s("분홍", 0xF27BB2L)
        )
    ),
    FanDeckStrip(
        "자주·분홍 2/5",
        listOf(
            s("장미", 0xD98C9AL),
            s("차분한 자주·분홍", 0xB692A9L),
            s("선명한 자주·분홍", 0xE16FBFL),
            s("차분한 자주·분홍", 0xCA84B3L),
            s("선명한 자주·분홍", 0xEE6F88L),
            s("푸시아", 0xE04FA6L),
            s("핑크", 0xD65C8CL)
        )
    ),
    FanDeckStrip(
        "자주·분홍 3/5",
        listOf(
            s("차분한 자주·분홍", 0xA27A7FL),
            s("차분한 자주·분홍", 0xB16B9BL),
            s("차분한 자주·분홍", 0xC359A4L),
            s("분홍", 0xD24E86L),
            s("마젠타", 0xC02A7AL),
            s("차분한 자주·분홍", 0xA6497AL),
            s("선명한 자주·분홍", 0xBB3658L)
        )
    ),
    FanDeckStrip(
        "자주·분홍 4/5",
        listOf(
            s("차분한 자주·분홍", 0x98586CL),
            s("차분한 자주·분홍", 0x9C4997L),
            s("자주", 0x8E3A62L),
            s("차분한 자주·분홍", 0x665063L),
            s("차분한 자주·분홍", 0x7B464FL),
            s("선명한 자주·분홍", 0x882883L),
            s("와인", 0x7A2E3AL)
        )
    ),
    FanDeckStrip(
        "자주·분홍 5/5",
        listOf(
            s("자두", 0x5E3A57L),
            s("플럼", 0x6E2A4FL),
            s("버건디", 0x5E2A30L),
            s("짙은 자주·분홍", 0x441C41L)
        )
    )
)

/** 견본집 전체 200색(장 순서·장 안 순서 그대로). */
val COMMON_FAN_DECK_SWATCHES: List<FanDeckSwatch> = COMMON_FAN_DECK_STRIPS.flatMap { it.swatches }

private val swatchNameByArgb: Map<Long, String> = COMMON_FAN_DECK_SWATCHES.associate { it.argb to it.name }

/** 견본집 안 색이면 그 이름, 아니면 null. 이름은 겹칠 수 있어 화면에서는 늘 HEX와 함께 보인다. */
fun commonFanDeckSwatchName(argb: Long): String? = swatchNameByArgb[argb]
