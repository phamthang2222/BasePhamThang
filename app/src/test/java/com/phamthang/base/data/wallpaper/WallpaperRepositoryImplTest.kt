package com.phamthang.base.data.wallpaper

import app.cash.turbine.test
import com.phamthang.base.domain.wallpaper.Wallpaper
import com.phamthang.base.domain.wallpaper.WallpaperSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class WallpaperRepositoryImplTest {

    private val api = mockk<WallpaperApi>()
    private val dao = mockk<WallpaperDao>(relaxUnitFun = true)
    private val repository = WallpaperRepositoryImpl(api, dao)

    private val downloaded = WallpaperEntity(
        id = 1,
        category = "Nature",
        path = "old.jpg",
        localPath = "local.jpg",
        state = WallpaperEntity.STATE_DOWNLOADED,
        typeFrom = WallpaperEntity.FROM_SERVER,
        isRewarded = true
    )

    @Test
    fun `refresh keeps what the device already has`() = runTest {
        coEvery { api.getAll() } returns listOf(
            WallpaperDto(1, "Nature", "new.jpg"),
            WallpaperDto(2, "City", "city.mp4")
        )
        coEvery { dao.getAll() } returns listOf(downloaded)

        assertTrue(repository.refresh().isSuccess)

        coVerify {
            dao.insertAll(
                listOf(
                    downloaded.copy(path = "new.jpg"),
                    WallpaperEntity(2, "City", "city.mp4", null, WallpaperEntity.STATE_DEFAULT, WallpaperEntity.FROM_SERVER, false)
                )
            )
        }
    }

    @Test
    fun `refresh skips broken entries`() = runTest {
        coEvery { api.getAll() } returns listOf(WallpaperDto(null, "Nature", "a.jpg"), WallpaperDto(3, "Nature", null))
        coEvery { dao.getAll() } returns emptyList()

        assertTrue(repository.refresh().isSuccess)

        coVerify { dao.insertAll(emptyList()) }
    }

    @Test
    fun `refresh without network fails and leaves the saved list alone`() = runTest {
        coEvery { api.getAll() } throws IOException("offline")

        assertTrue(repository.refresh().exceptionOrNull() is IOException)

        coVerify(exactly = 0) { dao.insertAll(any()) }
    }

    @Test
    fun `refresh lets a cancelled coroutine stop`() = runTest {
        coEvery { api.getAll() } throws CancellationException("screen closed")

        try {
            repository.refresh()
            fail("The cancellation was swallowed")
        } catch (expected: CancellationException) {
            assertEquals("screen closed", expected.message)
        }
    }

    @Test
    fun `observed wallpapers are domain models`() = runTest {
        every { dao.observeAll() } returns flowOf(listOf(downloaded))

        repository.observeAll().test {
            assertEquals(
                listOf(
                    Wallpaper(
                        id = 1,
                        category = "Nature",
                        path = "old.jpg",
                        localPath = "local.jpg",
                        isDownloaded = true,
                        source = WallpaperSource.SERVER,
                        isRewarded = true
                    )
                ),
                awaitItem()
            )
            awaitComplete()
        }
    }

    @Test
    fun `save writes the values that installed apps already use`() = runTest {
        repository.save(Wallpaper(id = 5, category = "Mine", path = "me.jpg", source = WallpaperSource.DEVICE))

        coVerify { dao.insert(WallpaperEntity(5, "Mine", "me.jpg", null, 0, "FROM_DEVICE", false)) }
    }
}
