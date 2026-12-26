package com.postcardmemory.ui.detail

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import com.postcardmemory.data.Postcard
import com.postcardmemory.ui.components.PostcardLayoutStyle
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private const val PHOTO_PAN_SENSITIVITY = 0.45f

private data class PhotoTransformValues(
    val offsetX: Float,
    val offsetY: Float,
    val zoom: Float
)

private fun Postcard.photoTransformFor(layout: PostcardLayoutStyle): PhotoTransformValues =
    when (layout) {
        PostcardLayoutStyle.POLAROID -> PhotoTransformValues(
            offsetX = polaroidPhotoOffsetX,
            offsetY = polaroidPhotoOffsetY,
            zoom = polaroidPhotoZoom
        )

        PostcardLayoutStyle.TAPED_FILM -> PhotoTransformValues(
            offsetX = tapedFilmPhotoOffsetX,
            offsetY = tapedFilmPhotoOffsetY,
            zoom = tapedFilmPhotoZoom
        )

        PostcardLayoutStyle.STAMP,
        PostcardLayoutStyle.LETTER -> PhotoTransformValues(
            offsetX = stampPhotoOffsetX,
            offsetY = stampPhotoOffsetY,
            zoom = stampPhotoZoom
        )
    }

private fun DetailViewModel.applyPhotoTransformFor(
    layout: PostcardLayoutStyle,
    offsetX: Float,
    offsetY: Float,
    zoom: Float
) {
    when (layout) {
        PostcardLayoutStyle.POLAROID -> {
            setPolaroidPhotoOffsetPreview(offsetX, offsetY)
            savePolaroidPhotoOffset(offsetX, offsetY)
            setPolaroidPhotoZoomPreview(zoom)
            savePolaroidPhotoZoom(zoom)
        }

        PostcardLayoutStyle.TAPED_FILM -> {
            setTapedFilmPhotoOffsetPreview(offsetX, offsetY)
            saveTapedFilmPhotoOffset(offsetX, offsetY)
            setTapedFilmPhotoZoomPreview(zoom)
            saveTapedFilmPhotoZoom(zoom)
        }

        PostcardLayoutStyle.STAMP,
        PostcardLayoutStyle.LETTER -> {
            setStampPhotoOffsetPreview(offsetX, offsetY)
            saveStampPhotoOffset(offsetX, offsetY)
            setStampPhotoZoomPreview(zoom)
            saveStampPhotoZoom(zoom)
        }
    }
}

/**
 * 엽서 앞면 사진의 이동(pan)과 확대(zoom) 제스처.
 * 첫 터치를 놓치지 않도록 두 감지기를 모두 [CoroutineStart.UNDISPATCHED]로 띄우며,
 * 낙서·마스킹테이프 탭과 TAPED_FILM 사진 바깥 영역의 기존 차단 규칙을 그대로 유지한다.
 */
internal fun Modifier.postcardPhotoTransformGesture(
    selectedLayout: PostcardLayoutStyle,
    postcardPreviewSize: () -> IntSize,
    latestPostcard: () -> Postcard?,
    latestControlsEnabled: () -> Boolean,
    latestCustomizationPage: () -> Int,
    viewModel: DetailViewModel
): Modifier =
    pointerInput(selectedLayout) {
        var tapedFilmDragArmed = true
        var photoTransformGestureSnapshotPending = true

        coroutineScope {
            launch(start = CoroutineStart.UNDISPATCHED) {
                awaitEachGesture {
                    val down =
                        awaitFirstDown(
                            requireUnconsumed = false
                        )
                    tapedFilmDragArmed =
                        selectedLayout != PostcardLayoutStyle.TAPED_FILM ||
                            isPositionInsideTapedFilmPhotoBounds(
                                position = down.position,
                                previewSize = postcardPreviewSize(),
                                stampPhotoScale =
                                    latestPostcard()
                                        ?.stampPhotoScale
                                        ?: 1f
                            )
                    photoTransformGestureSnapshotPending = true
                }
            }

            launch(start = CoroutineStart.UNDISPATCHED) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (
                        !latestControlsEnabled() ||
                        latestCustomizationPage() == DOODLE_TAB_PAGE_INDEX ||
                        latestCustomizationPage() == MASKING_TAPE_TAB_PAGE_INDEX
                    ) {
                        // 마스킹테이프 탭에서는 사진 레이어의 pan/zoom을 꺼둔다 —
                        // 개별 마스킹테이프의 두 손가락 조작과 경쟁하지 않게 하기 위함.
                        return@detectTransformGestures
                    }

                    if (
                        selectedLayout == PostcardLayoutStyle.TAPED_FILM &&
                        !tapedFilmDragArmed
                    ) {
                        return@detectTransformGestures
                    }

                    val current =
                        latestPostcard()
                            ?: return@detectTransformGestures

                    if (photoTransformGestureSnapshotPending) {
                        viewModel.recordPhotoTransformSnapshotForUndo()
                        photoTransformGestureSnapshotPending = false
                    }

                    val old = current.photoTransformFor(selectedLayout)
                    val previewSize = postcardPreviewSize()
                    val newZoom = (old.zoom * zoom).coerceIn(1f, 3f)
                    val newOffsetX =
                        if (previewSize.width > 0) {
                            (
                                old.offsetX -
                                    (pan.x / previewSize.width) *
                                    PHOTO_PAN_SENSITIVITY * 2f
                                ).coerceIn(-1f, 1f)
                        } else {
                            old.offsetX
                        }
                    val newOffsetY =
                        if (previewSize.height > 0) {
                            (
                                old.offsetY -
                                    (pan.y / previewSize.height) *
                                    PHOTO_PAN_SENSITIVITY * 2f
                                ).coerceIn(-1f, 1f)
                        } else {
                            old.offsetY
                        }

                    viewModel.applyPhotoTransformFor(
                        layout = selectedLayout,
                        offsetX = newOffsetX,
                        offsetY = newOffsetY,
                        zoom = newZoom
                    )
                }
            }
        }
    }
