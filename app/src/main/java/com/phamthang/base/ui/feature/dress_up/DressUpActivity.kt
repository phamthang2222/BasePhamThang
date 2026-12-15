package com.phamthang.base.ui.feature.dress_up

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.recyclerview.widget.LinearLayoutManager
import com.esotericsoftware.spine.Skin
import com.esotericsoftware.spine.android.SpineController
import com.esotericsoftware.spine.android.SpineView
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityDressUpBinding
import com.phamthang.base.extention.collectLifecycleFlow
import com.phamthang.base.extention.tap
import com.phamthang.base.extention.visibleOrGone
import com.phamthang.base.model.outfit.DressUpCharacter
import com.phamthang.base.model.outfit.Outfit
import com.phamthang.base.ui.feature.dress_up.adapter.OutfitCategoryAdapter
import com.phamthang.base.ui.feature.dress_up.adapter.OutfitCategoryUi
import com.phamthang.base.ui.feature.dress_up.adapter.OutfitItemAdapter
import com.phamthang.base.ui.feature.dress_up.adapter.OutfitItemUi
import com.phamthang.base.utils.Constants
import dagger.hilt.android.AndroidEntryPoint

/**
 * Dress-up demo on Spine 4.2: every garment is a Spine skin, the worn outfit is
 * a runtime-composed skin (base + one skin per category).
 */
@AndroidEntryPoint
class DressUpActivity : BaseActivity<DressUpVM, ActivityDressUpBinding>() {

    private val categoryAdapter = OutfitCategoryAdapter { viewModel.selectCategory(it) }
    private val itemAdapter = OutfitItemAdapter { viewModel.toggleItem(it) }

    private var spineView: SpineView? = null
    private var appliedOutfit: Outfit? = null

    override fun createViewModel(): Class<DressUpVM> = DressUpVM::class.java

    override fun getViewDataBinding(): ActivityDressUpBinding = ActivityDressUpBinding.inflate(layoutInflater)

    override fun initView() {
        binding.icBack.tap { onBackPressCustom() }
        binding.btnRandom.tap { viewModel.randomize() }
        binding.btnRetry.tap { viewModel.load() }
        binding.rvCategory.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvCategory.adapter = categoryAdapter
        binding.rvItems.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvItems.adapter = itemAdapter
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { render(it) }
    }

    private fun render(state: DressUpUiState) {
        binding.progress.visibleOrGone(state is DressUpUiState.Loading)
        binding.layoutError.visibleOrGone(state is DressUpUiState.Error)
        binding.btnRandom.visibleOrGone(state is DressUpUiState.Ready)
        if (state !is DressUpUiState.Ready) return

        attachSpineView(state.character)
        applyOutfit(state.character, state.outfit)

        categoryAdapter.submitList(state.categories.map { OutfitCategoryUi(it, it == state.selectedCategory) })
        itemAdapter.submitList(state.visibleItems.map { item ->
            OutfitItemUi(
                item = item,
                thumbnail = state.character.thumbnails[item.skinName],
                worn = state.outfit[item.category] == item.skinName
            )
        })
    }

    private fun attachSpineView(character: DressUpCharacter) {
        if (spineView != null) return
        val controller = SpineController { controller ->
            controller.animationState.setAnimation(0, Constants.Spine.ANIM_IDLE, true)
        }
        spineView = SpineView.loadFromDrawable(character.drawable, this, controller).also {
            binding.spineContainer.addView(
                it,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            )
        }
    }

    /** Builds one skin from base + worn items and plays the short "dress-up" pose when it changes. */
    private fun applyOutfit(character: DressUpCharacter, outfit: Outfit) {
        if (outfit == appliedOutfit) return
        val isFirstApply = appliedOutfit == null
        appliedOutfit = outfit

        val data = character.drawable.skeletonData
        val composed = Skin("outfit")
        data.findSkin(character.catalog.baseSkinName)?.let { composed.addSkin(it) }
        outfit.values.filterNotNull().forEach { skinName ->
            data.findSkin(skinName)?.let { composed.addSkin(it) }
        }

        val skeleton = character.drawable.skeleton
        skeleton.setSkin(composed)
        skeleton.setSlotsToSetupPose()

        if (!isFirstApply) {
            val state = character.drawable.animationState
            state.setAnimation(0, Constants.Spine.ANIM_DRESS_UP, false)
            state.addAnimation(0, Constants.Spine.ANIM_IDLE, true, 0f)
        }
    }

    override fun onDestroy() {
        spineView = null
        super.onDestroy()
    }
}
