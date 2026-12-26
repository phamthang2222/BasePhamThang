package com.phamthang.base.data.video

import java.io.File

interface VideoStore {
    /** A new, not yet existing file for the next recording. */
    fun newVideoFile(): Result<File>
}
