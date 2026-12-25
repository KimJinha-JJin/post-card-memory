package com.postcardmemory.ui.detail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** 배경을 뗀 그림 파일과, 핀셋·경계 계산에 쓰는 불투명 표본점. */
internal class StickerCutout(
    val uri: Uri,
    val silhouette: List<Offset>
)

/**
 * 사진 스티커의 누끼를 만드는 일만 맡는다: ML Kit 배경 제거, 결과 PNG 저장, 윤곽 표본점 계산,
 * 누끼 사본 만들기. 172일차에 DetailViewModel에서 나눴다.
 *
 * 스티커 목록·진행 상태·되돌리기를 모르고 코루틴을 시작하지 않는다. 언제 부르고 취소할지, 실패를
 * 어떻게 보여 줄지, 만든 파일을 언제 지울지는 DetailViewModel이 정한다. 기억하는 것은 다시 쓰는
 * ML Kit 분리기 하나뿐이고, DetailViewModel.onCleared()가 [close]로 닫는다.
 */
internal class StickerCutoutMaker(
    private val context: Context
) {
    private var segmenter: SubjectSegmenter? = null

    /** 배경을 뗀 PNG를 cache/photo_stickers/에 저장하고 주소를 돌려준다. 실패는 예외로 알린다. */
    suspend fun removeBackground(sourceUri: Uri): Uri =
        withForeground(sourceUri) { foreground -> saveForeground(foreground) }

    /** [removeBackground]와 같고, 붙일 자리를 정할 윤곽도 함께 계산한다. */
    suspend fun removeBackgroundWithSilhouette(sourceUri: Uri): StickerCutout =
        withForeground(sourceUri) { foreground ->
            val silhouette = silhouetteOf(foreground)
            StickerCutout(uri = saveForeground(foreground), silhouette = silhouette)
        }

    /** [use]는 IO에서 실행하고, 성공·실패·취소와 상관없이 ML Kit이 준 그림을 놓는다. */
    private suspend fun <T> withForeground(
        sourceUri: Uri,
        use: (Bitmap) -> T
    ): T {
        val inputImage =
            withContext(Dispatchers.IO) {
                InputImage.fromFilePath(
                    context,
                    sourceUri
                )
            }

        val foregroundBitmap =
            currentSegmenter()
                .process(inputImage)
                .awaitResult()
                .foregroundBitmap
                ?: throw IllegalStateException(
                    "배경 제거 결과를 만들지 못했어."
                )

        return try {
            withContext(Dispatchers.IO) {
                use(foregroundBitmap)
            }
        } finally {
            if (!foregroundBitmap.isRecycled) {
                foregroundBitmap.recycle()
            }
        }
    }

    /**
     * 누끼 그림을 줄여 읽어 불투명 표본점을 만든다. 파일은 읽기만 하고, 읽지 못하면 빈 목록이다.
     * IO에서 부른다.
     *
     * 알려진 문제(172일차 기록, 나누기 전부터 있었음): 크기만 읽는 첫 decodeStream은 정상일 때도
     * null이라 여기서 늘 빈 목록으로 끝난다. 동작이 바뀌는 수정이라 별도 작업으로 남겨 뒀다.
     */
    fun readSilhouette(
        cutoutUri: Uri
    ): List<Offset> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(cutoutUri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: return emptyList()
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return emptyList()

        var sampleSize = 1
        while (
            maxOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >=
            STICKER_CUTOUT_SILHOUETTE_DECODE_SIDE
        ) {
            sampleSize *= 2
        }
        val options =
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        val bitmap =
            context.contentResolver.openInputStream(cutoutUri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return emptyList()
        return try {
            silhouetteOf(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun silhouetteOf(bitmap: Bitmap): List<Offset> =
        photoStickerCutoutSilhouette(
            width = bitmap.width,
            height = bitmap.height
        ) { x, y ->
            (bitmap.getPixel(x, y) ushr 24) >= PHOTO_STICKER_CUTOUT_ALPHA_THRESHOLD
        }

    /** 누끼 파일을 cache/photo_stickers/에 새 이름으로 복사한다. 실패하면 null. IO에서 부른다. */
    fun copyToCache(
        sourceUri: Uri,
        newId: String
    ): Uri? {
        val sourcePath =
            sourceUri.path ?: return null
        val sourceFile =
            File(sourcePath)

        if (!sourceFile.exists() || !sourceFile.canRead()) {
            return null
        }

        val stickerCacheDir =
            File(
                context.cacheDir,
                "photo_stickers"
            )

        if (
            !stickerCacheDir.exists() &&
            !stickerCacheDir.mkdirs()
        ) {
            return null
        }

        val destFile =
            File(
                stickerCacheDir,
                "duplicated_" +
                        newId +
                        "_" +
                        System.currentTimeMillis() +
                        ".png"
            )

        return runCatching {
            sourceFile.copyTo(
                destFile,
                overwrite = true
            )
            Uri.fromFile(destFile)
        }.getOrNull()
    }

    fun close() {
        segmenter?.close()
        segmenter = null
    }

    private fun currentSegmenter(): SubjectSegmenter {
        segmenter?.let { return it }

        val options =
            SubjectSegmenterOptions.Builder()
                .enableForegroundBitmap()
                .build()
        val newSegmenter =
            SubjectSegmentation.getClient(
                options
            )

        segmenter =
            newSegmenter

        return newSegmenter
    }

    private fun saveForeground(
        bitmap: Bitmap
    ): Uri {
        val stickerCacheDir =
            File(
                context.cacheDir,
                "photo_stickers"
            )

        if (
            !stickerCacheDir.exists() &&
            !stickerCacheDir.mkdirs()
        ) {
            throw IllegalStateException(
                "스티커 캐시 폴더를 만들지 못했어."
            )
        }

        val outputFile =
            File(
                stickerCacheDir,
                "removed_background_" +
                        System.currentTimeMillis() +
                        ".png"
            )

        val outputBitmap =
            if (
                bitmap.config ==
                Bitmap.Config.ARGB_8888
            ) {
                bitmap
            } else {
                bitmap.copy(
                    Bitmap.Config.ARGB_8888,
                    false
                )
            }

        FileOutputStream(outputFile).use { stream ->
            val saved =
                outputBitmap.compress(
                    Bitmap.CompressFormat.PNG,
                    100,
                    stream
                )

            if (!saved) {
                throw IllegalStateException(
                    "스티커 PNG를 저장하지 못했어."
                )
            }
        }

        if (outputBitmap != bitmap) {
            outputBitmap.recycle()
        }

        return Uri.fromFile(outputFile)
    }

    private suspend fun <T> Task<T>.awaitResult(): T =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { result ->
                if (continuation.isActive) {
                    continuation.resume(result)
                }
            }

            addOnFailureListener { exception ->
                if (continuation.isActive) {
                    continuation.resumeWithException(
                        exception
                    )
                }
            }
        }
}

// 표본점 계산용으로 누끼 그림을 줄여 읽을 때의 긴 변 기준(px).
private const val STICKER_CUTOUT_SILHOUETTE_DECODE_SIDE = 512
