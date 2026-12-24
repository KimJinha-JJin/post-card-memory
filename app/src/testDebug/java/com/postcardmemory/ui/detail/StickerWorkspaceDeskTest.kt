package com.postcardmemory.ui.detail

import android.app.Application
import android.content.ContextWrapper
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Looper
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.postcardmemory.R
import java.io.File
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/** 171일차: 도구를 키워 그리고 위아래로 옮겨도 누르는 칸은 작업대의 3분의 1씩 그대로여야 한다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class StickerWorkspaceDeskTest {
    /** 단위 테스트에는 앱 리소스가 실리지 않아 실제 그림 파일을 이름으로 찾아 준다. */
    private class PictureResources(base: Resources) : Resources(base.assets, base.displayMetrics, base.configuration) {
        override fun getValue(id: Int, outValue: TypedValue, resolveRefs: Boolean) {
            outValue.type = TypedValue.TYPE_STRING
            outValue.string = pictureFile(id).path
        }

        override fun getDrawable(id: Int, theme: Theme?): Drawable = BitmapDrawable(this, picture(id))
    }

    private fun onScreen(widthDp: Int, heightDp: Int, enabled: Boolean, block: (View, Float, List<Int>) -> Unit) {
        RuntimeEnvironment.setQualifiers("w${widthDp}dp-h${heightDp}dp-xxhdpi")
        val made = mutableListOf<Int>()
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
        try {
            val activity = controller.get()
            val context = object : ContextWrapper(activity) {
                private val pictures = PictureResources(activity.resources)
                override fun getResources(): Resources = pictures
            }
            activity.setContent {
                CompositionLocalProvider(LocalContext provides context) {
                StickerWorkspace(
                    photos = emptyList(), texts = emptyList(), labels = emptyList(), enabled = enabled,
                    onMake = { made += it }, onPhoto = {}, onText = {}, onLabel = {},
                    onRemoveText = {}, onRemoveLabel = {}, modifier = Modifier.fillMaxWidth()
                )
                }
            }
            settle()
            block(activity.findViewById(android.R.id.content), activity.resources.displayMetrics.density, made)
        } finally {
            controller.pause().stop().destroy()
            // 다음 Compose 화면 테스트가 남은 프레임 예약을 물려받지 않도록 메인 루퍼를 비운다.
            repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }
        }
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))

    private fun View.tap(x: Float, y: Float) {
        val now = android.os.SystemClock.uptimeMillis()
        for ((action, at) in listOf(MotionEvent.ACTION_DOWN to now, MotionEvent.ACTION_UP to now + 40)) {
            MotionEvent.obtain(now, at, action, x, y, 0).also { dispatchTouchEvent(it); it.recycle() }
        }
        settle()
    }

    @Test
    fun eachThirdOfTheDesk_startsItsOwnTool_onTallAndLowScreens() {
        for ((w, h, desk) in listOf(Triple(384, 780, 165), Triple(360, 640, 122))) {
            onScreen(w, h, enabled = true) { view, d, made ->
                val cell = (w - 40) / 3f
                val expected = mutableListOf<Int>()
                for (index in 0..2) for (x in listOf(3f, cell / 2, cell - 3f)) for (y in listOf(4f, desk / 2f, desk - 9f)) {
                    view.tap((20 + cell * index + x) * d, y * d)
                    expected += index
                }
                assertEquals("${w}x$h", expected, made)
            }
        }
    }

    @Test
    fun disabledDesk_startsNothing() = onScreen(384, 780, enabled = false) { view, d, made ->
        for (x in listOf(70f, 190f, 310f)) view.tap(x * d, 80 * d)
        assertTrue(made.isEmpty())
    }

    @Test
    fun toolPictures_keepTheMarginThatHoldsTheirShadows() {
        for (id in listOf(R.drawable.sticker_workspace_photo, R.drawable.sticker_workspace_text, R.drawable.sticker_workspace_label)) {
            val picture = picture(id)
            val last = picture.width - 1
            assertEquals(picture.width, picture.height)
            for (i in 0..last) for ((x, y) in listOf(i to 0, i to last, 0 to i, last to i)) {
                assertTrue("그림자가 가장자리에서 잘림", Color.alpha(picture.getPixel(x, y)) <= 3)
            }
        }
    }
}

private fun pictureFile(id: Int): File {
    val name = R.drawable::class.java.fields.first { it.getInt(null) == id }.name
    return listOf(File("src/main/res/drawable-nodpi/$name.png"), File("app/src/main/res/drawable-nodpi/$name.png")).first(File::isFile)
}

private fun picture(id: Int): Bitmap = BitmapFactory.decodeFile(pictureFile(id).path)
