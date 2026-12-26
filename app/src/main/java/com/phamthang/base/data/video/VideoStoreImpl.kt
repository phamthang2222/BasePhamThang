package com.phamthang.base.data.video

import android.content.Context
import android.os.Environment
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

class VideoStoreImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : VideoStore {

    override fun newVideoFile(): Result<File> = runCatching {
        val folder = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
            ?: File(context.filesDir, "videos").apply { mkdirs() }
        File(folder, "effect_${System.currentTimeMillis()}.mp4")
    }
}
