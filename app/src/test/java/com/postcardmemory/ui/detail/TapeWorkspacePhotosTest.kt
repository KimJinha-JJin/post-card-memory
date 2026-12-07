package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.concurrent.CancellationException

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],manifest=Config.NONE,application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TapeWorkspacePhotosTest {
    @get:Rule val temp=TemporaryFolder()
    private val context by lazy {object:ContextWrapper(RuntimeEnvironment.getApplication()){
        override fun getFilesDir()=File(temp.root,"files").apply {mkdirs()}
        override fun getCacheDir()=File(temp.root,"cache").apply {mkdirs()}
    }}
    private fun draft():MaskingTapeItem {
        val photo=File(temp.root,"stash-source.png")
        val b=Bitmap.createBitmap(12,8,Bitmap.Config.ARGB_8888).apply {eraseColor(0xFF123456.toInt())}
        photo.outputStream().use {b.compress(Bitmap.CompressFormat.PNG,100,it)};b.recycle()
        return MaskingTapeItem(style=MaskingTapeStyle.PHOTO,photoUri=Uri.fromFile(photo))
    }
    @Test fun successfulUseOwnsNewPostcardCopyAndKeepsSource()=runBlocking {
        val d=draft();var result:MaskingTapeItem?=null
        assertTrue(useTapeWithIndependentPhoto(context,7,d,{true}){result=it})
        assertNotEquals(d.photoUri,result!!.photoUri);assertNotEquals(d.id,result!!.id)
        assertTrue(File(d.photoUri!!.path!!).isFile);assertTrue(File(result!!.photoUri!!.path!!).isFile)
    }
    @Test fun lateCopyAfterSessionInvalidationNeverCallsUseAndCleansOnlyNewCopy()=runBlocking {
        val d=draft();var calls=0;var checks=0
        assertFalse(useTapeWithIndependentPhoto(context,7,d,{++checks==1}){calls++})
        assertEquals(0,calls);assertTrue(File(d.photoUri!!.path!!).isFile)
        assertTrue(File(context.filesDir,"masking_tape_photos/7").listFiles().orEmpty().isEmpty())
    }
    @Test fun cancellationAfterCopyIsRethrownAndDoesNotDeleteSource()=runBlocking {
        val d=draft();var checks=0
        try{useTapeWithIndependentPhoto(context,7,d,{if(++checks==1)true else throw CancellationException()}){fail()};fail()}catch(_:CancellationException){}
        assertTrue(File(d.photoUri!!.path!!).isFile)
        assertTrue(File(context.filesDir,"masking_tape_photos/7").listFiles().orEmpty().isEmpty())
    }
    @Test fun creationCleanupOnlyTouchesOwnedCacheFiles()=runBlocking {
        val d=draft();val session=TapePhotoCreation(context)
        val made=session.import(d.photoUri!!);assertTrue(File(made.photoUri!!.path!!).isFile)
        session.clear();assertFalse(File(made.photoUri!!.path!!).exists());assertTrue(File(d.photoUri!!.path!!).isFile)
    }
}
