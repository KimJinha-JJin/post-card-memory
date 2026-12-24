package com.postcardmemory.ui.detail

import com.postcardmemory.data.Postcard
import com.postcardmemory.data.PostcardRepository

/** 사진 위치 한 쌍. 가로·세로는 늘 함께 바뀌고 함께 저장된다. */
internal data class PhotoOffsetValue(
    val x: Float,
    val y: Float
)

/**
 * 사진 조정 한 종류(크기·블러·위치·확대)가 다른 종류와 다른 점만 담는다: 엽서의 어느 칸인지,
 * 허용 범위, Room의 어느 UPDATE로 쓰는지, 실패했을 때의 안내 문구.
 *
 * 172일차에 DetailViewModel의 같은 모양 저장 함수 9개를 하나로 모으면서 나눴다. 화면 상태를 언제
 * 바꾸는지, 이전 저장을 취소하는지, 어떤 순서로 저장하는지는 여기서 정하지 않는다 — 상태·Job·
 * Mutex를 가진 DetailViewModel(savePhotoAdjustment)이 그대로 맡는다.
 *
 * [isSame]은 값이 같은지를 소수 자체로 비교한다. 0과 -0을 같다고 봐야 되돌리기가 필요 없는 저장을
 * 만들지 않는데, 상자에 담긴 Float나 data class의 equals는 둘을 다르다고 한다.
 */
internal class PhotoAdjustment<T : Any>(
    val errorMessage: String,
    val normalize: (T) -> T,
    val isSame: (T, T) -> Boolean,
    val read: (Postcard) -> T,
    val write: (Postcard, T) -> Postcard,
    val persist: suspend PostcardRepository.(id: Long, value: T) -> Unit
)

/**
 * 사진 조정 9종. 새 종류는 여기에 만들고 [all]에 넣으면 저장·되돌리기·나가기 전 대기에 함께 들어간다.
 * (Room 칸과 UPDATE는 따로 필요하다.)
 */
internal object PhotoAdjustments {

    val stampScale = single(
        min = 0.7f,
        max = 1.3f,
        errorMessage = "사진 크기를 저장하지 못했어.",
        read = { it.stampPhotoScale },
        write = { postcard, value -> postcard.copy(stampPhotoScale = value) },
        persist = { id, value -> updatePostcardStampPhotoScale(id, value) }
    )

    val polaroidScale = single(
        min = 0.75f,
        max = 1.05f,
        errorMessage = "사진 크기를 저장하지 못했어.",
        read = { it.polaroidPhotoScale },
        write = { postcard, value -> postcard.copy(polaroidPhotoScale = value) },
        persist = { id, value -> updatePostcardPolaroidPhotoScale(id, value) }
    )

    val edgeBlur = single(
        min = 0f,
        max = 1f,
        errorMessage = "가장자리 블러를 저장하지 못했어.",
        read = { it.photoEdgeBlur },
        write = { postcard, value -> postcard.copy(photoEdgeBlur = value) },
        persist = { id, value -> updatePostcardPhotoEdgeBlur(id, value) }
    )

    val stampOffset = offset(
        read = { PhotoOffsetValue(it.stampPhotoOffsetX, it.stampPhotoOffsetY) },
        write = { postcard, value ->
            postcard.copy(stampPhotoOffsetX = value.x, stampPhotoOffsetY = value.y)
        },
        persist = { id, value -> updatePostcardStampPhotoOffset(id, value.x, value.y) }
    )

    val polaroidOffset = offset(
        read = { PhotoOffsetValue(it.polaroidPhotoOffsetX, it.polaroidPhotoOffsetY) },
        write = { postcard, value ->
            postcard.copy(polaroidPhotoOffsetX = value.x, polaroidPhotoOffsetY = value.y)
        },
        persist = { id, value -> updatePostcardPolaroidPhotoOffset(id, value.x, value.y) }
    )

    val tapedFilmOffset = offset(
        read = { PhotoOffsetValue(it.tapedFilmPhotoOffsetX, it.tapedFilmPhotoOffsetY) },
        write = { postcard, value ->
            postcard.copy(tapedFilmPhotoOffsetX = value.x, tapedFilmPhotoOffsetY = value.y)
        },
        persist = { id, value -> updatePostcardTapedFilmPhotoOffset(id, value.x, value.y) }
    )

    val stampZoom = zoom(
        read = { it.stampPhotoZoom },
        write = { postcard, value -> postcard.copy(stampPhotoZoom = value) },
        persist = { id, value -> updatePostcardStampPhotoZoom(id, value) }
    )

    val polaroidZoom = zoom(
        read = { it.polaroidPhotoZoom },
        write = { postcard, value -> postcard.copy(polaroidPhotoZoom = value) },
        persist = { id, value -> updatePostcardPolaroidPhotoZoom(id, value) }
    )

    val tapedFilmZoom = zoom(
        read = { it.tapedFilmPhotoZoom },
        write = { postcard, value -> postcard.copy(tapedFilmPhotoZoom = value) },
        persist = { id, value -> updatePostcardTapedFilmPhotoZoom(id, value) }
    )

    /** 되돌리기·다시 실행이 값을 적용하는 순서(크기 → 위치 → 확대 → 블러). */
    val all: List<PhotoAdjustment<*>> = listOf(
        stampScale,
        polaroidScale,
        stampOffset,
        polaroidOffset,
        tapedFilmOffset,
        stampZoom,
        polaroidZoom,
        tapedFilmZoom,
        edgeBlur
    )

    private fun single(
        min: Float,
        max: Float,
        errorMessage: String,
        read: (Postcard) -> Float,
        write: (Postcard, Float) -> Postcard,
        persist: suspend PostcardRepository.(Long, Float) -> Unit
    ) = PhotoAdjustment(
        errorMessage = errorMessage,
        normalize = { it.coerceIn(min, max) },
        isSame = { a, b -> a == b },
        read = read,
        write = write,
        persist = persist
    )

    private fun zoom(
        read: (Postcard) -> Float,
        write: (Postcard, Float) -> Postcard,
        persist: suspend PostcardRepository.(Long, Float) -> Unit
    ) = single(
        min = 1f,
        max = 3f,
        errorMessage = "사진 확대 배율을 저장하지 못했어.",
        read = read,
        write = write,
        persist = persist
    )

    private fun offset(
        read: (Postcard) -> PhotoOffsetValue,
        write: (Postcard, PhotoOffsetValue) -> Postcard,
        persist: suspend PostcardRepository.(Long, PhotoOffsetValue) -> Unit
    ) = PhotoAdjustment(
        errorMessage = "사진 위치를 저장하지 못했어.",
        normalize = { PhotoOffsetValue(it.x.coerceIn(-1f, 1f), it.y.coerceIn(-1f, 1f)) },
        isSame = { a, b -> a.x == b.x && a.y == b.y },
        read = read,
        write = write,
        persist = persist
    )
}

/**
 * 되돌리기 한 건: 그 순간의 사진 조정 9종. 엽서 전체를 들고 있지만 [valueOf]로 사진 조정 값만 꺼낼 수
 * 있어, 되돌리기가 배경·글귀 같은 다른 칸을 옛 값으로 덮지 못한다.
 */
internal class PhotoTransformSnapshot(
    private val source: Postcard
) {
    fun <T : Any> valueOf(adjustment: PhotoAdjustment<T>): T =
        adjustment.read(source)
}
