package com.phamthang.base.ui.feature.camera

import app.cash.turbine.test
import com.phamthang.base.data.video.VideoStore
import com.phamthang.base.domain.effect.EffectChoice
import com.phamthang.base.domain.effect.EffectChoiceRepository
import com.phamthang.base.domain.hand.HandGesture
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CameraVMTest {

    private val videoStore = mockk<VideoStore>()
    private val repository = mockk<EffectChoiceRepository>()
    private val handTracking = mockk<HandTrackingSession>(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        coEvery { repository.load() } returns Result.success(EffectChoice.DEFAULT)
        coEvery { repository.save(any()) } returns Result.success(Unit)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = CameraVM(videoStore, repository, handTracking)

    @Test
    fun `restores the saved choice`() = runTest {
        val saved = EffectChoice.DEFAULT.next(HandGesture.FIST)
        coEvery { repository.load() } returns Result.success(saved)
        viewModel().uiState.test {
            assertEquals(EffectChoice.DEFAULT, awaitItem().choice)
            assertEquals(saved, awaitItem().choice)
        }
    }

    @Test
    fun `changes and saves the effect of a gesture`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitItem()
            viewModel.onEffectSlotClick(HandGesture.FIST)
            val choice = awaitItem().choice
            assertNull(choice[HandGesture.FIST])
            testScheduler.advanceUntilIdle()
            coVerify { repository.save(choice) }
            cancelAndIgnoreRemainingEvents()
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
