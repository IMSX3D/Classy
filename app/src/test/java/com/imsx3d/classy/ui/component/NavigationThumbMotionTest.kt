package com.imsx3d.classy.ui.component

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.MotionDurationScale
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import com.imsx3d.classy.ui.classy.ClassyTabBarState
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.selects.select
import org.junit.Assert.*
import org.junit.Test

class NavigationThumbMotionTest {
    private class Clock : MonotonicFrameClock {
        val requests = Channel<CompletableDeferred<Long>>(Channel.UNLIMITED)
        var time = 0L
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            val request = CompletableDeferred<Long>()
            requests.send(request)
            return onFrame(request.await())
        }
        suspend fun frame() {
            requests.receive().complete(time)
            time += 16_666_667L
            yield()
        }
        suspend fun finish(job: Job) {
            while (!job.isCompleted) {
                select<Unit> {
                    job.onJoin { }
                    requests.onReceive { it.complete(time); time += 16_666_667L }
                }
                yield()
            }
            job.join()
        }
    }

    @Test fun rapidReturnToOriginalTabFinishesAtOriginalPosition() = runBlocking {
        withTimeout(5_000) {
            val clock = Clock()
            withContext(clock) {
                val state = ClassyTabBarState()
                state.moveTo(0, animate = false)
                val outward = launch(start = CoroutineStart.UNDISPATCHED) { state.moveTo(1, animate = true) }
                repeat(3) { clock.frame() }
                assertTrue(state.value > 0f && state.value < 1.2f)
                outward.cancelAndJoin()
                val returning = launch(start = CoroutineStart.UNDISPATCHED) { state.moveTo(0, animate = true) }
                clock.finish(returning)
                assertEquals(0f, state.value, 0.001f)
                assertEquals(0, state.targetIndex)
            }
        }
    }

    @Test fun systemAnimationScaleZeroStillReachesSelection() = runBlocking {
        withTimeout(5_000) {
            val clock = Clock()
            val disabled = object : MotionDurationScale { override val scaleFactor = 0f }
            withContext(clock + disabled) {
                val state = ClassyTabBarState()
                state.moveTo(0, animate = false)
                val job = launch(start = CoroutineStart.UNDISPATCHED) { state.moveTo(2, animate = true) }
                clock.finish(job)
                assertEquals(2f, state.value, 0.001f)
                assertEquals(2, state.targetIndex)
            }
        }
    }

    @Test fun firstPlacementSnapsEvenWhenAnimationRequested() = runBlocking {
        withTimeout(5_000) {
            withContext(Clock()) {
                val state = ClassyTabBarState()
                assertFalse(state.placed)
                state.moveTo(3, animate = true)
                assertTrue(state.placed)
                assertEquals(3f, state.value, 0.001f)
            }
        }
    }

    @Test fun contentExpansionDoesNotOvershootOrReverse() {
        val animation = TargetBasedAnimation(sleepyContentSizeSpec<Float>(), Float.VectorConverter, 0f, 1f)
        var previous = 0f
        var time = 0L
        while (time <= animation.durationNanos) {
            val value = animation.getValueFromNanos(time)
            assertTrue(value >= previous - 0.0001f)
            assertTrue(value in 0f..1f)
            previous = value
            time += 8_333_333L
        }
        assertEquals(1f, animation.getValueFromNanos(animation.durationNanos), 0.001f)
    }
}
