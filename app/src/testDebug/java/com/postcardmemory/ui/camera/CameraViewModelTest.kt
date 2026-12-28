package com.postcardmemory.ui.camera

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.postcardmemory.data.Postcard
import com.postcardmemory.ui.ScreenViewModelHarness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 실제 [CameraViewModel]: 찍은 사진을 확인하고 자르고 저장하거나 버리는 흐름과 임시 파일 정리.
 * 카메라 장치만 없어서, 카메라가 파일을 다 쓴 직후부터 실제 코드를 그대로 돌린다. 셔터 자체는 실기기 몫이다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CameraViewModelTest : ScreenViewModelHarness() {
    private fun open() = owned(CameraViewModel(repository, context))

    private fun shot(name: String = "temp_1.jpg", write: (File) -> Unit = ::jpeg) =
        File(files, "postcards_temp/$name").apply { parentFile!!.mkdirs(); write(this) }

    private fun jpeg(file: File) {
        val bitmap = Bitmap.createBitmap(240, 120, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF3366CC.toInt()) }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        bitmap.recycle()
    }

    /** 카메라가 파일 저장을 마쳤다고 알려 온 순간(onImageSaved). */
    private fun CameraViewModel.cameraWrote(file: File) {
        CameraViewModel::class.java.getDeclaredField("pendingSourcePath").apply { isAccessible = true }.set(this, file.absolutePath)
        CameraViewModel::class.java.getDeclaredMethod("preparePhotoForCropping", File::class.java).apply { isAccessible = true }.invoke(this, file)
    }

    private fun CameraViewModel.toCrop(file: File) {
        cameraWrote(file)
        await("자르기 준비") { captureState.value is CaptureState.CropReady }
    }

    private fun CameraViewModel.save(viewport: Float = 300f) = saveCroppedPhoto(1f, 0f, 0f, viewport)
    private fun saved() = File(files, "postcards").listFiles().orEmpty().toList()

    @Test
    fun shutterBeforeCameraIsReady_isAnError_andMakesNoFile() {
        val vm = open()
        vm.capturePhoto()
        assertEquals(CaptureState.Error("카메라가 아직 준비되지 않았어."), vm.captureState.value)
        assertTrue(files.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun save_registersASquarePhoto_thenClearsTheTemporaryOne_andLeavesOnce() {
        val vm = open()
        val source = shot()
        vm.toCrop(source)
        assertEquals(CaptureState.CropReady(source.absolutePath, 240, 120), vm.captureState.value)
        assertFalse("저장 전에는 떠나지 않는다", vm.claimSuccessExit())
        val inserted = mutableListOf<Postcard>()
        onDao = { name, args -> assertEquals("insertPostcard", name); inserted += args[0] as Postcard; 41L }
        vm.save()
        await("저장") { vm.captureState.value is CaptureState.Success && !source.exists() }
        val done = vm.captureState.value as CaptureState.Success
        assertEquals(41L, done.postcardId)
        assertEquals(done.imagePath, inserted.single().imagePath)
        assertTrue(Regex("\\d{4}-\\d{2}-\\d{2}").matches(inserted.single().title))
        val picture = BitmapFactory.decodeFile(done.imagePath)
        assertEquals("짧은 변에 맞춘 정사각형", 120 to 120, picture.width to picture.height)
        assertTrue(vm.claimSuccessExit()); assertFalse("한 번만 넘어간다", vm.claimSuccessExit())
    }

    @Test
    fun save_whenDatabaseFails_leavesNoOrphanPhoto() {
        val vm = open()
        val source = shot()
        vm.toCrop(source)
        onDao = { _, _ -> throw IllegalStateException("DB 가득 참") }
        vm.save()
        await("실패") { vm.captureState.value == CaptureState.Error("DB 가득 참") && !source.exists() }
        assertTrue(saved().isEmpty())
        assertFalse(vm.claimSuccessExit())
    }

    @Test
    fun save_tappedTwice_registersOnce() {
        val vm = open()
        vm.toCrop(shot())
        onDao = { _, _ -> 1L }
        vm.save(); vm.save()
        await("저장") { vm.captureState.value is CaptureState.Success }
        repeat(5) { settle() }
        assertEquals(listOf("insertPostcard"), daoCalls)
        assertEquals(1, saved().size)
    }

    @Test
    fun leavingWhileSaving_showsNoError_andClearsTheTemporaryPhoto() {
        val vm = open()
        val source = shot()
        vm.toCrop(source)
        val gate = CountDownLatch(1)
        onDao = { _, _ -> check(gate.await(20, TimeUnit.SECONDS)); 1L }
        vm.save()
        await("DB에 닿음") { daoCalls.size == 1 }
        leaveScreen()
        gate.countDown()
        await("임시 사진 정리") { !source.exists() }
        repeat(5) { settle() }
        assertEquals("취소는 오류로 보이지 않는다", CaptureState.Saving, vm.captureState.value)
    }

    /** 175일차: DB 등록이 끝난 뒤 취소가 도착해도, 그 엽서가 가리키는 사진은 지우지 않는다. */
    @Test
    fun leavingWhileTheRowIsBeingInserted_keepsThePhotoTheRowPointsTo() {
        val vm = open()
        val source = shot()
        vm.toCrop(source)
        val gate = CountDownLatch(1)
        val inserted = mutableListOf<Postcard>()
        onDao = { _, args -> check(gate.await(20, TimeUnit.SECONDS)); inserted += args[0] as Postcard; 1L }
        vm.save()
        await("DB에 닿음") { daoCalls.size == 1 }
        leaveScreen()
        gate.countDown()
        await("임시 사진 정리") { !source.exists() }
        repeat(5) { settle() }
        assertTrue("등록된 엽서의 사진이 남아 있다", File(inserted.single().imagePath).isFile)
    }

    @Test
    fun unreadablePhoto_isAnError_andIsRemoved() {
        val vm = open()
        val source = shot { it.writeText("사진이 아님") }
        vm.cameraWrote(source)
        await("오류") { vm.captureState.value is CaptureState.Error }
        assertFalse(source.exists())
    }

    @Test
    fun discard_returnsToTheCamera_andRemovesOnlyThatPhoto() {
        val vm = open()
        val other = shot("temp_other.jpg")
        val source = shot()
        vm.discardCapturedPhoto()
        assertEquals("찍은 게 없으면 아무 일도 없다", CaptureState.Idle, vm.captureState.value)
        vm.toCrop(source)
        vm.discardCapturedPhoto()
        assertEquals(CaptureState.Idle, vm.captureState.value)
        await("버린 사진 정리") { !source.exists() }
        assertTrue(other.exists()); assertTrue(daoCalls.isEmpty())
    }

    @Test
    fun leavingBeforeSaving_removesTheTemporaryPhoto() {
        val vm = open()
        val source = shot()
        vm.toCrop(source)
        leaveScreen()
        assertFalse(source.exists()); assertTrue(saved().isEmpty())
    }

    @Test
    fun save_withoutACropArea_isAnError_andRegistersNothing() {
        val vm = open()
        vm.toCrop(shot())
        vm.save(viewport = 0f)
        assertEquals(CaptureState.Error("사진 자르기 영역을 확인하지 못했어."), vm.captureState.value)
        assertTrue(daoCalls.isEmpty()); assertTrue(saved().isEmpty())
    }
}
