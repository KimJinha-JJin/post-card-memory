package com.postcardmemory.ui.detail

import com.postcardmemory.utils.StashedPhotoSticker

/**
 * 110일차: 스티커 통에서 꺼낸 조각의 모양(오림 가장자리·뒤집기). 조준 미리보기도 같은
 * 모양으로 그리고(167일차), [aimStickerId] 스티커가 만들어지는 순간 [applyTo]로 입힌다.
 * 다른 조준에서 만든 스티커에는 아무것도 바꾸지 않는다.
 */
internal data class StashedStickerShape(
    val aimStickerId: String,
    val edgeStyle: PhotoStickerEdgeStyle,
    val edgeSeed: Long,
    val flipHorizontal: Boolean,
    val flipVertical: Boolean
) {
    fun applyTo(item: PhotoStickerItem): PhotoStickerItem =
        if (item.id != aimStickerId) {
            item
        } else {
            item.copy(
                edgeStyle = edgeStyle,
                edgeSeed = edgeSeed,
                flipHorizontal = flipHorizontal,
                flipVertical = flipVertical
            )
        }
}

internal fun StashedPhotoSticker.shapeFor(aimStickerId: String): StashedStickerShape =
    StashedStickerShape(
        aimStickerId = aimStickerId,
        edgeStyle = edgeStyle,
        edgeSeed = edgeSeed,
        flipHorizontal = flipHorizontal,
        flipVertical = flipVertical
    )
