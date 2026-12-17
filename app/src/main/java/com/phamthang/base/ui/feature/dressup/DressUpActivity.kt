package com.phamthang.base.ui.feature.dressup

import android.view.LayoutInflater
import android.widget.TextView
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.isVisible
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityDressUpBinding
import com.phamthang.base.databinding.ItemOutfitBinding
import com.phamthang.base.extention.collectLifecycleFlow
import com.phamthang.base.extention.tap
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class DressUpActivity : BaseActivity<DressUpViewModel, ActivityDressUpBinding>() {

    override fun createViewModel(): Class<DressUpViewModel> = DressUpViewModel::class.java

    override fun getViewDataBinding(): ActivityDressUpBinding =
        ActivityDressUpBinding.inflate(layoutInflater)

    override fun initView() {
        binding.composeScene.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val state by viewModel.uiState.collectAsState()
                DressUpScene(
                    state = state,
                    modifier = Modifier,
                    onLoadingChanged = { loading -> binding.progressLoading.isVisible = loading }
                )
            }
        }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { state -> renderOutfitButtons(state) }
    }

    private fun renderOutfitButtons(state: DressUpUiState) {
        val container = binding.layoutOutfits
        if (container.childCount != state.outfits.size) {
            container.removeAllViews()
            state.outfits.forEach { outfit ->
                val item = ItemOutfitBinding.inflate(LayoutInflater.from(this), container, false)
                item.root.tag = outfit.id
                item.root.setText(outfit.nameRes)
                item.root.tap { viewModel.selectOutfit(outfit.id) }
                container.addView(item.root)
            }
        }
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i) as? TextView ?: continue
            val selected = child.tag == state.selectedOutfitId
            child.isSelected = selected
            child.setBackgroundResource(
                if (selected) R.drawable.bg_select_language else R.drawable.bg_unselect_language
            )
        }
    }
}
