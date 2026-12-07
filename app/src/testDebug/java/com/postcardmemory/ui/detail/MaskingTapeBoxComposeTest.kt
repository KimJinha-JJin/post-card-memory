package com.postcardmemory.ui.detail

import android.app.Application
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File
import java.time.Duration
import kotlin.math.ceil

/** debug Preview 자체를 Compose/View로 그린다. 기기 시스템 내비가 아닌 견본 safe-area다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],manifest=Config.NONE,application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class MaskingTapeBoxComposeTest {
    @Test fun previewHost_rendersRealComposeAtScreenSizesWithoutTouchingUserStorage() {
        val out=File(if(File("src/main").exists())"build" else "app/build","reports/masking-tape-a1").apply {mkdirs()}
        for((w,h) in listOf(360 to 740,390 to 844,412 to 915))for(buttons in listOf(false,true))
            for(fontScale in if(w==360 && buttons)listOf(1f,2f) else listOf(1f)) {
            RuntimeEnvironment.setQualifiers("w${w}dp-h${h}dp-mdpi")
            val controller=Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
            try {
                val activity=controller.get()
                @Suppress("DEPRECATION")
                activity.resources.updateConfiguration(activity.resources.configuration.apply {this.fontScale=fontScale},activity.resources.displayMetrics)
                // JVM 기본 설정은 앱 리소스를 자동 로드하지 않는다. 현재 Gradle이 링크한
                // 리소스만 추가한다(연구 폴더/기존 APK/절대경로에 의존하지 않음).
                val linked=File(if(File("src/main").exists())"build" else "app/build",
                    "intermediates/linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_")
                assertTrue("현재 빌드의 리소스 패키지 필요",linked.isFile)
                val cookie=AssetManager::class.java.getDeclaredMethod("addAssetPath",String::class.java)
                    .invoke(activity.assets,linked.absolutePath) as Int
                assertTrue(cookie>0)
                val bounds=mutableMapOf<String,Rect>();val scroll=ScrollState(0)
                activity.setContent { MaskingTapeBoxStudy(empty=w==360,full=w==412,buttons=buttons,
                    panelScroll=scroll,onBounds={name,rect->bounds[name]=rect}) }
                val root=activity.findViewById<View>(android.R.id.content)
                fun layout(){root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));root.layout(0,0,w,h)}
                // 도크 높이(onSizeChanged)→패널 높이→스크롤 한계가 프레임을 거쳐 반영되므로, 고정 3회가 아니라
                // 배치와 스크롤 한계가 두 번 연속 같아질 때까지 진행한다(검사 조건은 그대로).
                fun settle(){var last="";var same=0
                    repeat(40){Snapshot.sendApplyNotifications();layout();shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
                        val now="$bounds ${scroll.value}/${scroll.maxValue}";if(now==last){if(++same>=2)return}else same=0;last=now}
                    fail("배치가 안정되지 않음")}
                settle()
                assertEquals((w-40)*.8f,bounds.getValue("card").width,1.1f)
                // 요구사항은 상자 전체에 접근 가능한 스크롤 위치가 존재하는 것이다.
                // 맨 끝 여백까지 밀면 큰 글꼴에서 상자 윗부분이 오히려 viewport 위로 나간다.
                val needed=ceil((bounds.getValue("mine").bottom-(bounds.getValue("dock").top-12)).coerceAtLeast(0f)).toInt()
                runBlocking {scroll.scrollTo((scroll.value+needed).coerceAtMost(scroll.maxValue))}
                settle()
                val bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
                root.draw(Canvas(bitmap))
                println("A1_LAYOUT width=$w height=$h buttons=$buttons fontScale=$fontScale card=${bounds["card"]} mine=${bounds["mine"]} dock=${bounds["dock"]} scroll=${scroll.value}/${scroll.maxValue}")
                assertTrue("상자 앞판 전체가 도크 위로 접근 가능",bounds.getValue("mine").bottom<=bounds.getValue("dock").top)
                assertEquals("스크롤 후 상자 전체 높이 접근",96f,bounds.getValue("mine").height,1f)
                assertTrue("후속 60dp 당김 여유",bounds.getValue("mine").bottom+60<=h-(if(buttons)48 else 24))
                assertEquals("스크롤은 엽서 크기를 바꾸지 않음",(w-40)*.8f,bounds.getValue("card").width,1.1f)
                val colors=IntArray(w*h).also {bitmap.getPixels(it,0,w,0,0,w,h)}
                assertTrue("Compose 내용이 그려져야 함",colors.toSet().size>100)
                File(out,"compose-preview-${w}-${if(buttons)"buttons" else "gesture"}-font${fontScale.toInt()}.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
            } finally {controller.pause().stop().destroy()
                // 다음 화면(같은 JVM의 다른 Compose 테스트 포함)이 남은 프레임 예약을 물려받지 않게 루퍼를 비운다.
                repeat(10){shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))}}
        }
    }
}
