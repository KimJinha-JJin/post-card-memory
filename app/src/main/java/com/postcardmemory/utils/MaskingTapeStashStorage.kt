package com.postcardmemory.utils

import com.postcardmemory.ui.detail.MaskingTapePatternKind
import com.postcardmemory.ui.detail.MaskingTapeStyle
import java.io.File
import java.io.InputStream
import java.io.IOException
import java.util.Base64
import java.util.UUID
import java.util.concurrent.CancellationException

internal data class StashedTape(
    val id:String,val name:String,val style:MaskingTapeStyle,val base:Long,val pattern:Long,
    val kind:MaskingTapePatternKind,val alpha:Float,val photoName:String?=null,val createdAt:Long=System.currentTimeMillis()
)
internal data class TapeStashSnapshot(val entries:List<StashedTape>,val writable:Boolean)
internal sealed interface TapeStashResult {
    data class Saved(val entry:StashedTape):TapeStashResult
    data object Full:TapeStashResult
    data object Failed:TapeStashResult
}

/** 엽서 소유 폴더와 독립. 순서=목록 순서, 새 항목은 맨 뒤. 손상/미지원 목록은 읽기 전용. */
internal object MaskingTapeStashStorage {
    const val MAX=10
    private const val VERSION="TAPE_STASH_V1"
    private val lock=Any()
    fun root(filesDir:File)=File(filesDir,"masking_tape_stash")
    private fun safeLayout(filesDir:File)=runCatching {
        val r=File(filesDir.canonicalFile,"masking_tape_stash")
        r.canonicalFile==r && File(r,"items").canonicalFile==File(r,"items") && File(r,"index.txt").canonicalFile==File(r,"index.txt")
    }.getOrDefault(false)
    private fun safeId(id:String)=runCatching {UUID.fromString(id).toString()==id}.getOrDefault(false)
    fun photoFile(filesDir:File,tape:StashedTape):File? {
        val name=tape.photoName?:return null
        if(!safeLayout(filesDir))return null
        if(!safeId(tape.id)||!Regex("original\\.(jpg|jpeg|png|webp|heic|heif)").matches(name))return null
        val dir=File(root(filesDir),"items/${tape.id}").canonicalFile
        val parent=File(root(filesDir),"items").canonicalFile
        if(dir!=File(parent,tape.id))return null
        return File(dir,name).canonicalFile.takeIf {it.parentFile==dir}
    }
    fun read(filesDir:File):TapeStashSnapshot=synchronized(lock){
        if(!safeLayout(filesDir))return@synchronized TapeStashSnapshot(emptyList(),false)
        val index=File(root(filesDir),"index.txt")
        if(!index.exists())return@synchronized TapeStashSnapshot(emptyList(),true)
        try {
            if(index.canonicalFile.parentFile!=root(filesDir).canonicalFile)return@synchronized TapeStashSnapshot(emptyList(),false)
            val lines=index.readLines(Charsets.UTF_8)
            if(lines.firstOrNull()!=VERSION)return@synchronized TapeStashSnapshot(emptyList(),false)
            val raw=lines.drop(1).filter {it.isNotBlank()};val parsed=raw.mapNotNull(::parse)
            TapeStashSnapshot(parsed,parsed.size==raw.size && parsed.map {it.id}.toSet().size==parsed.size && parsed.size<=MAX)
        } catch(_:IOException){TapeStashSnapshot(emptyList(),false)}
    }
    fun stash(filesDir:File,design:StashedTape,openPhoto:(()->InputStream?)?=null,extension:String=".jpg",
              readable:(File)->Boolean={it.length()>0},idFactory:()->String={UUID.randomUUID().toString()},
              write:(File,String)->Boolean=ConfirmedEditStateStorage::writeTextAtomically):TapeStashResult=synchronized(lock){
        val current=read(filesDir);if(!current.writable)return@synchronized TapeStashResult.Failed
        if(current.entries.size>=MAX)return@synchronized TapeStashResult.Full
        val id=idFactory();if(!safeId(id)||current.entries.any {it.id==id})return@synchronized TapeStashResult.Failed
        if(design.name.isBlank() || !design.alpha.isFinite() || design.alpha !in 0f..1f)return@synchronized TapeStashResult.Failed
        val dir=File(root(filesDir),"items/$id")
        if(dir.canonicalFile.parentFile!=File(root(filesDir),"items").canonicalFile || !dir.mkdirs())return@synchronized TapeStashResult.Failed
        var registered=false
        try {
            val photo=if(design.style==MaskingTapeStyle.PHOTO){
                val ext=extension.lowercase().takeIf {it in listOf(".jpg",".jpeg",".png",".webp",".heic",".heif")}?:".jpg"
                val file=File(dir,"original$ext")
                val input=openPhoto?.invoke()?:throw IOException("사진 원본 없음")
                input.use {src->file.outputStream().buffered().use {dst->src.copyTo(dst)}}
                if(!readable(file))throw IOException("사진 검증 실패")
                file.name
            } else null
            val entry=design.copy(id=id,photoName=photo)
            if(!save(filesDir,current.entries+entry,write))return@synchronized TapeStashResult.Failed
            registered=true;TapeStashResult.Saved(entry)
        } catch(e:CancellationException){throw e}
        catch(_:IOException){TapeStashResult.Failed}
        finally {if(!registered)dir.deleteRecursively()}
    }
    fun rename(filesDir:File,id:String,name:String,write:(File,String)->Boolean=ConfirmedEditStateStorage::writeTextAtomically):Boolean=synchronized(lock){
        val current=read(filesDir)
        current.writable && name.isNotBlank() && current.entries.any {it.id==id} && save(filesDir,current.entries.map {if(it.id==id)it.copy(name=name) else it},write)
    }
    fun reorder(filesDir:File,expected:List<String>,order:List<String>,write:(File,String)->Boolean=ConfirmedEditStateStorage::writeTextAtomically):Boolean=synchronized(lock){
        val current=read(filesDir)
        if(!current.writable || current.entries.map {it.id}!=expected || order.size!=expected.size || order.toSet()!=expected.toSet())return@synchronized false
        val byId=current.entries.associateBy {it.id}
        save(filesDir,order.map {byId.getValue(it)},write)
    }
    fun remove(filesDir:File,id:String,write:(File,String)->Boolean=ConfirmedEditStateStorage::writeTextAtomically):Boolean=synchronized(lock){
        if(!safeId(id))return@synchronized false
        val expected=File(File(root(filesDir).canonicalFile,"items"),id)
        if(!safeLayout(filesDir)||expected.canonicalFile!=expected)return@synchronized false
        val current=read(filesDir)
        if(!current.writable || !save(filesDir,current.entries.filterNot {it.id==id},write))return@synchronized false
        val dir=File(root(filesDir),"items/$id").canonicalFile
        if(dir.parentFile==File(root(filesDir),"items").canonicalFile)dir.deleteRecursively()
        true
    }
    private fun save(filesDir:File,entries:List<StashedTape>,write:(File,String)->Boolean):Boolean =
        write(File(root(filesDir),"index.txt"),(listOf(VERSION)+entries.map(::encode)).joinToString("\n",postfix="\n"))
    private fun encode(t:StashedTape)=listOf(t.id,Base64.getEncoder().encodeToString(t.name.toByteArray(Charsets.UTF_8)),t.style.name,t.base,t.pattern,t.kind.name,t.alpha,t.photoName?:"~",t.createdAt).joinToString("\t")
    private fun parse(line:String):StashedTape?=runCatching {
        val p=line.split('\t');require(p.size==9);require(safeId(p[0]))
        val name=String(Base64.getDecoder().decode(p[1]),Charsets.UTF_8);require(name.isNotBlank())
        val style=MaskingTapeStyle.valueOf(p[2]);val alpha=p[6].toFloat();require(alpha.isFinite() && alpha in 0f..1f)
        val photo=p[7].takeIf {it!="~"};require((style==MaskingTapeStyle.PHOTO)==(photo!=null))
        if(photo!=null)require(Regex("original\\.(jpg|jpeg|png|webp|heic|heif)").matches(photo))
        StashedTape(p[0],name,style,p[3].toLong(),p[4].toLong(),MaskingTapePatternKind.valueOf(p[5]),alpha,photo,p[8].toLong())
    }.getOrNull()
}
