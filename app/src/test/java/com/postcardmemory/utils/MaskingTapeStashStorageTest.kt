package com.postcardmemory.utils

import com.postcardmemory.ui.detail.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CancellationException
import kotlin.concurrent.thread

class MaskingTapeStashStorageTest {
    @get:Rule val temp=TemporaryFolder()
    private val root get()=temp.root
    private fun design(name:String="같은 이름",photo:Boolean=false)=StashedTape("",name,if(photo)MaskingTapeStyle.PHOTO else MaskingTapeStyle.CUSTOM,0xFFE8E4FF,0xFF9285D9,MaskingTapePatternKind.DOT,.78f)
    private fun add(name:String="같은 이름")=(MaskingTapeStashStorage.stash(root,design(name)) as TapeStashResult.Saved).entry
    @Test fun duplicatesAreIndependentAndAppendedInOrder(){val a=add();val b=add();assertNotEquals(a.id,b.id);assertEquals(listOf(a,b),MaskingTapeStashStorage.read(root).entries)}
    @Test fun reorderReloadRenameAndRemoveKeepRelativeOrder(){val a=add("가");val b=add("나");val c=add("다");assertTrue(MaskingTapeStashStorage.reorder(root,listOf(a.id,b.id,c.id),listOf(c.id,a.id,b.id)));assertTrue(MaskingTapeStashStorage.rename(root,a.id,"바뀐 이름"));assertEquals(listOf(c.id,a.id,b.id),MaskingTapeStashStorage.read(root).entries.map {it.id});assertTrue(MaskingTapeStashStorage.remove(root,a.id));assertEquals(listOf(c.id,b.id),MaskingTapeStashStorage.read(root).entries.map {it.id})}
    @Test fun failedWriteNeverReplacesExistingIndexOrOrder(){val a=add();val original=File(MaskingTapeStashStorage.root(root),"index.txt").readBytes();assertEquals(TapeStashResult.Failed,MaskingTapeStashStorage.stash(root,design(),write={_,_->false}));assertFalse(MaskingTapeStashStorage.rename(root,a.id,"새 이름",write={_,_->false}));assertFalse(MaskingTapeStashStorage.remove(root,a.id,write={_,_->false}));assertFalse(MaskingTapeStashStorage.reorder(root,listOf(a.id),listOf(a.id),write={_,_->false}));assertArrayEquals(original,File(MaskingTapeStashStorage.root(root),"index.txt").readBytes())}
    @Test fun missingUnknownOrMalformedIndexNeverBecomesEmptyWritableData(){val a=add();val file=File(MaskingTapeStashStorage.root(root),"index.txt");file.appendText("future\tdata\n");val before=file.readBytes();assertFalse(MaskingTapeStashStorage.read(root).writable);assertEquals(listOf(a),MaskingTapeStashStorage.read(root).entries);assertEquals(TapeStashResult.Failed,MaskingTapeStashStorage.stash(root,design()));assertArrayEquals(before,file.readBytes());file.writeText("TAPE_STASH_V2\nunknown\n");assertFalse(MaskingTapeStashStorage.read(root).writable)}
    @Test fun fullEvenWhenConcurrentNeverDeletesOrReplaces(){val gate=CountDownLatch(1);val workers=List(14){thread {gate.await();MaskingTapeStashStorage.stash(root,design())}};gate.countDown();workers.forEach {it.join()};assertEquals(10,MaskingTapeStashStorage.read(root).entries.size);assertEquals(TapeStashResult.Full,MaskingTapeStashStorage.stash(root,design()))}
    @Test fun reorderRejectsMissingDuplicateAndStaleIds(){val a=add();val b=add();val ids=listOf(a.id,b.id);assertFalse(MaskingTapeStashStorage.reorder(root,ids,listOf(a.id,a.id)));assertFalse(MaskingTapeStashStorage.reorder(root,ids,listOf(a.id)));add();assertFalse(MaskingTapeStashStorage.reorder(root,ids,ids.reversed()))}
    @Test fun photoOwnershipIsIndependentInBothDirections(){val source=File(root,"postcard-A.jpg").apply {writeText("original")};val result=MaskingTapeStashStorage.stash(root,design(photo=true),openPhoto={source.inputStream()}) as TapeStashResult.Saved;val photo=MaskingTapeStashStorage.photoFile(root,result.entry)!!;val b=File(root,"postcard-B.jpg");photo.copyTo(b);source.delete();assertEquals("original",photo.readText());assertTrue(MaskingTapeStashStorage.remove(root,result.entry.id));assertEquals("original",b.readText())}
    @Test fun failedPhotoCopyAndValidationLeaveNoIndexEntry(){assertEquals(TapeStashResult.Failed,MaskingTapeStashStorage.stash(root,design(photo=true),openPhoto={null}));assertEquals(TapeStashResult.Failed,MaskingTapeStashStorage.stash(root,design(photo=true),openPhoto={ByteArrayInputStream(byteArrayOf(1))},readable={false}));assertTrue(MaskingTapeStashStorage.read(root).entries.isEmpty());assertTrue(File(MaskingTapeStashStorage.root(root),"items").listFiles().orEmpty().isEmpty())}
    @Test fun cancellationIsNotSwallowedAndOnlyOwnedAttemptIsCleaned(){add();try{MaskingTapeStashStorage.stash(root,design(photo=true),openPhoto={throw CancellationException()});fail()}catch(_:CancellationException){};assertEquals(1,MaskingTapeStashStorage.read(root).entries.size);assertEquals(1,File(MaskingTapeStashStorage.root(root),"items").listFiles()!!.size)}
    @Test fun uuidCollisionAndPathIdsCannotOverwriteResources(){val a=add();val before=MaskingTapeStashStorage.read(root);assertEquals(TapeStashResult.Failed,MaskingTapeStashStorage.stash(root,design(),idFactory={a.id}));assertEquals(before,MaskingTapeStashStorage.read(root));assertFalse(MaskingTapeStashStorage.remove(root,"../bad"));assertNull(MaskingTapeStashStorage.photoFile(root,a.copy(photoName="../../postcard-A.jpg")))}
    @Test fun missingPhotoIsPreservedWithoutCleanup(){val a=(MaskingTapeStashStorage.stash(root,design(photo=true),openPhoto={ByteArrayInputStream(byteArrayOf(1))}) as TapeStashResult.Saved).entry;MaskingTapeStashStorage.photoFile(root,a)!!.delete();assertEquals(listOf(a),MaskingTapeStashStorage.read(root).entries)}
}
