package com.postcardmemory.ui.detail


/*
 * 153일차 잉크 바의 9가지 잉크톤(검·흰·빨·주·노·초·파·남·보). 160일차에 고르는 화면이 색 견본집으로
 * 바뀌어 바 자체는 171일차에 지웠고, 색 목록은 견본집이 계속 쓴다. 저장은 기존처럼 고른 ARGB 하나라 저장 형식·Room은 그대로다.
 */

/** 낙서 기본 잉크톤과 순서. */
internal val DOODLE_INK_GRADIENT_STOPS: List<Long> = listOf(
    0xFF252525L, // 검정
    0xFFFFFFFFL, // 흰색
    0xFFB33A32L, // 빨강
    0xFFC8692DL, // 주황
    0xFFE0B43AL, // 노랑
    0xFF3E7A4EL, // 초록
    0xFF3C6FA8L, // 파랑
    0xFF30415FL, // 남색
    0xFF6A4A8CL  // 보라
)
