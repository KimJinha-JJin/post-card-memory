package com.postcardmemory.ui.components


/** 엽서 배경 위에 반복해서 표시할 패턴 종류 */
enum class PostcardBackgroundPattern(
    val label: String,
    val symbol: String
) {
    NONE("없음", "×"),
    DOTS("땡땡이", "●"),
    CHECKER("체크", "▦"),
    STRIPES("사선무늬", "╱"),
    WAVES("물결무늬", "〜"),
    GRID("격자무늬", "#"),
    CROSSHATCH("교차무늬", "▨"),
    SPECKLE("은은한 입자", "░"),
    HEISEI("잔꽃무늬", "❀")
}
