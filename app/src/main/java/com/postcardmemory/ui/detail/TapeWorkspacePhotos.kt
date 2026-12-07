package com.postcardmemory.ui.detail

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.postcardmemory.utils.*
import kotlinx.coroutines.*
import java.io.File
import java.io.IOException
import java.util.UUID

internal fun StashedTape.asTape(filesDir:File)=MaskingTapeItem(id=id,style=style,
    customBaseColorArgb=base,customPatternColorArgb=pattern,customPatternKind=kind,
    photoUri=MaskingTapeStashStorage.photoFile(filesDir,this)?.let(Uri::fromFile))

@Composable
internal fun rememberTapeRoll(tape:MaskingTapeItem,name:String):TapeRollDesign {
    val context=LocalContext.current
    val uri=tape.photoUri
    val bitmap by produceState<Bitmap?>(null,uri){
        value=if(uri==null)null else withContext(Dispatchers.IO){MaskingTapePhotoDecoder.decodeSampledBitmap(context,uri)}
    }
    return remember(tape.style,tape.customBaseColorArgb,tape.customPatternColorArgb,tape.customPatternKind,name,bitmap){TapeRollDesign.from(tape,name,bitmap)}
}

/** 이번 제작 세션의 cache 사본만 소유한다. 엽서·보관함 원본을 정리 대상으로 받지 않는다. */
internal class TapePhotoCreation(private val context:Context) {
    private val owned=mutableSetOf<File>()
    suspend fun import(uri:Uri):MaskingTapeItem {
        var file:File?=null
        try {
            val draft=withContext(Dispatchers.IO){
                val dir=File(context.cacheDir,"masking_tape_creation/${UUID.randomUUID()}")
                if(!dir.mkdirs())throw IOException("임시 사진 폴더를 만들지 못했어")
                val target=File(dir,"original.jpg");file=target;synchronized(owned){owned+=target}
                context.contentResolver.openInputStream(uri)?.use {input->target.outputStream().buffered().use {input.copyTo(it)}}?:throw IOException("사진을 열지 못했어")
                val bitmap=MaskingTapePhotoDecoder.decodeSampledBitmap(context,Uri.fromFile(target))?:throw IOException("사진을 열지 못했어")
                bitmap.recycle()
                MaskingTapeItem(style=MaskingTapeStyle.PHOTO,photoUri=Uri.fromFile(target))
            }
            return draft
        } catch(e:Exception){file?.let(::discard);throw e}
    }
    private fun discard(file:File){synchronized(owned){if(file in owned && (!file.exists() || file.delete())){owned.remove(file);file.parentFile?.delete()}}}
    fun clear(){synchronized(owned){owned.toList()}.forEach(::discard)}
}

/** 취소/화면 전환 뒤 늦은 복사 결과를 직접 부착 fallback으로 넘기지 않는다. */
internal suspend fun useTapeWithIndependentPhoto(context:Context,postcardId:Long,draft:MaskingTapeItem,current:()->Boolean,onUse:(MaskingTapeItem)->Unit):Boolean {
    var copy:Uri?=null;var transferred=false
    try {
        if(!current())return false
        if(draft.style==MaskingTapeStyle.PHOTO){
            val source=draft.photoUri?:throw IOException("사진 원본이 없어")
            withContext(Dispatchers.IO){copy=MaskingTapePhotoStorage.copyToMaskingTapePhotoStorage(context,postcardId,source)}
        }
        if(!current())return false
        // 호출부가 일부 상태를 반영한 뒤 예외를 내도 잠재적으로 참조된 사본을 지우지 않는다.
        transferred=true
        onUse(draft.copy(id=UUID.randomUUID().toString(),offset=null,rotationDegrees=0f,photoUri=copy?:draft.photoUri))
        return true
    } finally {
        if(!transferred && copy!=null)withContext(NonCancellable+Dispatchers.IO){MaskingTapePhotoStorage.deleteIfUnreferenced(context,copy,emptyList())}
    }
}
