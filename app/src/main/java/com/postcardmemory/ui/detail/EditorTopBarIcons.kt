package com.postcardmemory.ui.detail

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * 170일차: 편집 화면 상단바 4종과 더보기 메뉴 3종 전용 아이콘. 뒤로가기 화살표와 같은 2dp 선·직각 끝으로 맞췄다.
 * 색은 호출부 Icon의 tint가 정한다.
 */
internal object EditorTopBarIcons {
    /** 엽서 한 장과 그 위로 넘어가는 화살표. */
    val Flip: ImageVector by lazy {
        lineIcon("Flip", "M4 11.5H20V20.5H4ZM5 8C7.5 4 14 3.3 18 7M18.5 2.5V7.5H13.5")
    }

    val Save: ImageVector by lazy {
        lineIcon("Save", "M4 4H16L20 8V20H4ZM8 8.5H13M8 20V14H16V20")
    }

    val Share: ImageVector by lazy {
        lineIcon(
            "Share",
            "M15.9 6.2L8.1 10.8M8.1 13.2L15.9 17.8" +
                "M20.25 5A2.25 2.25 0 1 1 15.75 5A2.25 2.25 0 1 1 20.25 5Z" +
                "M8.25 12A2.25 2.25 0 1 1 3.75 12A2.25 2.25 0 1 1 8.25 12Z" +
                "M20.25 19A2.25 2.25 0 1 1 15.75 19A2.25 2.25 0 1 1 20.25 19Z"
        )
    }

    /** 받침에 담기는 화살표. */
    val Export: ImageVector by lazy {
        lineIcon("Export", "M12 3V15M6.5 9.5L12 15L17.5 9.5M4 16V20H20V16")
    }

    val Bookmark: ImageVector by lazy {
        lineIcon("Bookmark", "M6 4H18V19.2L12 15.2L6 19.2Z")
    }

    val FutureMail: ImageVector by lazy {
        lineIcon("FutureMail", "M4 6H20V18H4ZM4 7L12 13L20 7")
    }

    val Delete: ImageVector by lazy {
        lineIcon("Delete", "M4 7H20M9 7V4H15V7M6 7V20H18V7M10 11V16M14 11V16")
    }

    private fun lineIcon(name: String, pathData: String): ImageVector =
        ImageVector.Builder(
            name = "EditorTopBar.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(
            pathData = addPathNodes(pathData),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            strokeLineMiter = 10f
        ).build()
}
