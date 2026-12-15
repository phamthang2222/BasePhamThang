package com.phamthang.base.ui.feature.dress_up

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.recyclerview.widget.LinearLayoutManager
import com.esotericsoftware.spine.android.SpineController
import com.esotericsoftware.spine.android.SpineView
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityDressUpBinding
import com.phamthang.base.extention.collectLifecycleFlow
import com.phamthang.base.extention.tap
import com.phamthang.base.extention.visibleOrGone
import com.phamthang.base.model.outfit.DressUpCharacter
import com.phamthang.base.model.outfit.DressUpCharacterSpec
import com.phamthang.base.model.outfit.Outfit
import com.phamthang.base.model.outfit.OutfitSkinBuilder
import com.phamthang.base.ui.feature.dress_up.adapter.CharacterAdapter
import com.phamthang.base.ui.feature.dress_up.adapter.CharacterUi
import com.phamthang.base.ui.feature.dress_up.adapter.OutfitCategoryAdapter
import com.phamthang.base.ui.feature.dress_up.adapter.OutfitCategoryUi
import com.phamthang.base.ui.feature.dress_up.adapter.OutfitItemAdapter
import com.phamthang.base.ui.feature.dress_up.adapter.OutfitItemUi
import dagger.hilt.android.AndroidEntryPoint

/**
 * Dress-up demo on Spine 4.2. The worn outfit is turned into one runtime skin
 * (see [OutfitSkinBuilder]) and set on the skeleton; nothing is reloaded.
 */
@AndroidEntryPoint
class DressUpActivity : BaseActivity<DressUpVM, ActivityDressUpBinding>() {

    private val characterAdapter = CharacterAdapter { viewModel.selectCharacter(it) }
    private val categoryAdapter = OutfitCategoryAdapter { viewModel.selectCategory(it) }
    private val itemAdapter = OutfitItemAdapter { viewModel.toggleItem(it) }

    private var shownCharacter: DressUpCharacter? = null
    private var appliedOutfit: Outfit? = null

    override fun createViewModel(): Class<DressUpVM> = DressUpVM::class.java

    override fun getViewDataBinding(): ActivityDressUpBinding = ActivityDressUpBinding.inflate(layoutInflater)

    override fun initView() {
        binding.icBack.tap { onBackPressCustom() }
        binding.btnRandom.tap { viewModel.randomize() }
        binding.btnRetry.tap { viewModel.retry() }
        binding.rvCharacter.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvCharacter.adapter = characterAdapter
        binding.rvCategory.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvCategory.adapter = categoryAdapter
        binding.rvItems.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvItems.adapter = itemAdapter
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { render(it) }
    }

    private fun render(state: DressUpUiState) {
        characterAdapter.submitList(DressUpCharacterSpec.entries.map { CharacterUi(it, it == state.spec) })
        binding.progress.visibleOrGone(state is DressUpUiState.Loading)
        binding.layoutError.visibleOrGone(state is DressUpUiState.Error)
        binding.btnRandom.visibleOrGone(state is DressUpUiState.Ready)
        if (state !is DressUpUiState.Ready) {
            showCharacter(null)
            categoryAdapter.submitList(emptyList())
            itemAdapter.submitList(emptyList())
            return
        }

        showCharacter(state.character)
        applyOutfit(state)

        categoryAdapter.submitList(state.categories.map { OutfitCategoryUi(it, it == state.selectedCategory) })
        itemAdapter.submitList(state.visibleItems.map { item ->
            OutfitItemUi(
                item = item,
                thumbnail = state.character.thumbnails[item.id],
                worn = state.outfit[item.category] == item.id
            )
        })
    }

    /** Swaps the SpineView when the character changes (null = remove it). */
    private fun showCharacter(character: DressUpCharacter?) {
        if (character === shownCharacter) return
        shownCharacter = character
        appliedOutfit = null
        binding.spineContainer.removeAllViews()
        if (character == null) return

        val controller = SpineController { controller ->
            controller.animationState.setAnimation(0, character.spec.idleAnimation, true)
        }
        binding.spineContainer.addView(
            SpineView.loadFromDrawable(character.drawable, this, controller),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
    }

    /** Puts the outfit on and plays the short "changed" animation (not on first show). */
    private fun applyOutfit(state: DressUpUiState.Ready) {
        if (state.outfit == appliedOutfit) return
        val isFirstApply = appliedOutfit == null
        appliedOutfit = state.outfit

        val character = state.character
        val skeleton = character.drawable.skeleton
        skeleton.setSkin(
            OutfitSkinBuilder.build(character.drawable.skeletonData, character.spec.baseSkinName, state.wornItems)
        )
        skeleton.setSlotsToSetupPose()

        val changeAnimation = character.spec.changeAnimation
        if (!isFirstApply && changeAnimation != null) {
            val animationState = character.drawable.animationState
            animationState.setAnimation(0, changeAnimation, false)
            animationState.addAnimation(0, character.spec.idleAnimation, true, 0f)
        }
    }
}
