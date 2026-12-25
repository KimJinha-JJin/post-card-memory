package com.postcardmemory.ui.detail

import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 78일차 P0-2: 화면 이탈 상한 시간이 "대기"가 아니라 "저장"까지 끊던 문제.
 *
 * 상한 시간과 저장 생명주기를 분리하는 규칙은 [launchSaveAndAwaitWithUiTimeout]이라는 production 함수
 * 하나에 모여 있고, 아래 테스트는 그 함수를 직접 호출한다. 실제 화면 저장이 이 함수를 거쳐 끝까지 가는지는
 * PendingSaveViewModelTest.slowDraftSave_survivesTheTimeoutAndTheClosedScreen이 확인한다.
 */
class ExitSaveTimeoutTest {

    private fun saveScope() =
        CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Test
    fun saveFinishingWithinTheTimeout_reportsCompleted() = runBlocking {
        val scope = saveScope()
        val saved = AtomicBoolean(false)

        val completed = launchSaveAndAwaitWithUiTimeout(
            saveScope = scope,
            timeoutMillis = 2_000L
        ) {
            delay(20.milliseconds)
            saved.set(true)
        }

        assertTrue(completed)
        assertTrue(saved.get())
        scope.cancel()
    }

    @Test
    fun saveSlowerThanTheTimeout_stopsTheWaitButStillCompletesTheSave() = runBlocking {
        val scope = saveScope()
        val saved = AtomicBoolean(false)

        val completed = launchSaveAndAwaitWithUiTimeout(
            saveScope = scope,
            timeoutMillis = 50L
        ) {
            delay(400.milliseconds)
            saved.set(true)
        }

        // 화면은 붙잡지 않는다.
        assertFalse(completed)
        // 그러나 저장은 취소되지 않았다 — 끝까지 진행된다.
        assertFalse(saved.get())
        scope.coroutineContext.job.children.forEach { it.join() }
        assertTrue(saved.get())
        scope.cancel()
    }

    @Test
    fun saveSurvivesEvenWhenTheExitCoroutineIsCancelledRightAfterTheTimeout() = runBlocking {
        // 실제 화면 이탈: 대기하던 coroutine(= rememberCoroutineScope)이
        // navigation 직후 사라진다. 저장은 그것과 무관하게 끝나야 한다.
        val scope = saveScope()
        val saved = AtomicBoolean(false)
        val exitScope = saveScope()

        val exitJob = exitScope.launch {
            launchSaveAndAwaitWithUiTimeout(
                saveScope = scope,
                timeoutMillis = 50L
            ) {
                delay(400.milliseconds)
                saved.set(true)
            }
        }

        exitJob.join()
        exitScope.cancel()

        assertFalse(saved.get())
        scope.coroutineContext.job.children.forEach { it.join() }
        assertTrue(saved.get())
        scope.cancel()
    }
}
