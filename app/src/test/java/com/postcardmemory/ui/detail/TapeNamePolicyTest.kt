package com.postcardmemory.ui.detail

import android.app.Application
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],manifest=Config.NONE,application=Application::class)
class TapeNamePolicyTest {
    @Test fun countsVisibleHangulCombiningEmojiAndFlags(){assertEquals(1,TapeNamePolicy.count("가"));assertEquals(1,TapeNamePolicy.count("é"));assertEquals(1,TapeNamePolicy.count("👩‍👩‍👧‍👦"));assertEquals(1,TapeNamePolicy.count("🇰🇷"))}
    @Test fun savingTrimsKeepsEmptyAndRejectsBeyondTwelve(){assertEquals("기존",TapeNamePolicy.saved("   ","기존"));assertEquals("가".repeat(12),TapeNamePolicy.saved("가".repeat(12),"기존"));assertNull(TapeNamePolicy.saved("가".repeat(13),"기존"));assertEquals("새 이름",TapeNamePolicy.saved(" 새 이름 ","기존"))}
}
