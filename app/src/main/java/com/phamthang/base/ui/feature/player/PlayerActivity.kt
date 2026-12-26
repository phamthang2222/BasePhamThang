package com.phamthang.base.ui.feature.player

import android.content.Context
import android.content.Intent
import android.widget.MediaController
import android.widget.Toast
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.base.CommonVM
import com.phamthang.base.databinding.ActivityPlayerBinding
import dagger.hilt.android.AndroidEntryPoint
import java.io.File

@AndroidEntryPoint
class PlayerActivity : BaseActivity<CommonVM, ActivityPlayerBinding>() {

    override fun createViewModel(): Class<CommonVM> = CommonVM::class.java

    override fun getViewDataBinding(): ActivityPlayerBinding =
        ActivityPlayerBinding.inflate(layoutInflater)

    override fun initView() {
        val path = intent.getStringExtra(EXTRA_PATH)
        if (path == null) {
            finish()
            return
        }
        with(binding.videoView) {
            setMediaController(MediaController(this@PlayerActivity).also { it.setAnchorView(this) })
            setOnPreparedListener { player ->
                player.isLooping = true
                start()
            }
            setOnErrorListener { _, _, _ ->
                Toast.makeText(context, R.string.video_cannot_play, Toast.LENGTH_LONG).show()
                finish()
                true
            }
            setVideoPath(path)
        }
    }

    override fun bindViewModel() = Unit

    /** Plays a local file, so losing the connection must not cover it. */
    override fun onNetworkChanged(isConnected: Boolean) = Unit

    companion object {
        private const val EXTRA_PATH = "path"

        fun newIntent(context: Context, video: File): Intent =
            Intent(context, PlayerActivity::class.java).putExtra(EXTRA_PATH, video.absolutePath)
    }
}
