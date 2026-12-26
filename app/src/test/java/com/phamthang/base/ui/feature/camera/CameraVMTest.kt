package com.phamthang.base.ui.feature.camera

import app.cash.turbine.test
import com.phamthang.base.data.video.VideoStore
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.effect.EffectRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CameraVMTest {

    private val videoStore = mockk<VideoStore>()
    private val repository = mockk<EffectRepository>()
    private val handTracking = mockk<HandTrackingSession>(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        coEvery { repository.loadChosen() } returns Result.success(null)
        coEvery { repository.saveChosen(any()) } returns Result.success(Unit)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = CameraVM(videoStore, repository, handTracking)

    @Test
    fun `restores the effect that was chosen last`() = runTest {
        coEvery { repository.loadChosen() } returns Result.success(Effect.STARS)
        viewModel().uiState.test {
            assertEquals(Effect.entries.first(), awaitItem().chosenEffect)
            assertEquals(Effect.STARS, awaitItem().chosenEffect)
        }
    }

    @Test
    fun `chooses and saves an effect`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitItem()
            viewModel.onEffectClick(Effect.ENERGY)
            assertEquals(Effect.ENERGY, awaitItem().chosenEffect)
            testScheduler.advanceUntilIdle()
            coVerify { repository.saveChosen(Effect.ENERGY) }
        }
    }

    @Test
    fun `counts the seconds of a recording`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            assertEquals(RecordingState.Idle, awaitItem().recording)
            viewModel.onRecordingStarted()
            assertEquals(RecordingState.Recording(0), awaitItem().recording)
            assertEquals(RecordingState.Recording(1), awaitItem().recording)
            viewModel.onRecordingStopping()
            assertEquals(RecordingState.Saving, awaitItem().recording)
            viewModel.onRecordingFinished()
            assertEquals(RecordingState.Idle, awaitItem().recording)
        }
    }
}
