package com.phamthang.base.ui.feature.physics_demo

import android.annotation.SuppressLint
import android.graphics.Point
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import com.esotericsoftware.spine.android.SpineController
import com.esotericsoftware.spine.android.SpineView
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.base.CommonVM
import com.phamthang.base.databinding.ActivityPhysicsDemoBinding
import com.phamthang.base.extention.tap
import com.phamthang.base.utils.Constants
import dagger.hilt.android.AndroidEntryPoint

/**
 * Checks Spine 4.2 physics constraints on spine-android: drag the character and
 * hair / skirt / ribbons swing with inertia. No game engine involved.
 */
@AndroidEntryPoint
class PhysicsDemoActivity : BaseActivity<CommonVM, ActivityPhysicsDemoBinding>() {

    /** Latest finger position, in skeleton coordinates; null when not dragging. */
    @Volatile private var dragPosition: Point? = null
    private var lastDragPosition: Point? = null

    override fun createViewModel(): Class<CommonVM> = CommonVM::class.java

    override fun getViewDataBinding(): ActivityPhysicsDemoBinding = ActivityPhysicsDemoBinding.inflate(layoutInflater)

    override fun initView() {
        binding.icBack.tap { onBackPressCustom() }

        val controller = SpineController.Builder { controller ->
            controller.animationState.setAnimation(0, Constants.Spine.PHYSICS_ANIM_BLINK, true)
            controller.animationState.setAnimation(1, Constants.Spine.PHYSICS_ANIM_LOOP, true)
        }.setOnAfterUpdateWorldTransforms { controller ->
            // Move the whole skeleton by the finger delta; physics constraints react to that motion.
            val current = dragPosition
            val last = lastDragPosition
            lastDragPosition = current
            if (current == null || last == null) return@setOnAfterUpdateWorldTransforms
            val skeleton = controller.skeleton
            skeleton.setPosition(
                skeleton.x + (current.x - last.x),
                skeleton.y + (current.y - last.y)
            )
        }.build()

        val spineView = SpineView.loadFromAssets(
            Constants.Spine.PHYSICS_ATLAS,
            Constants.Spine.PHYSICS_SKELETON,
            this,
            controller
        )
        binding.spineContainer.addView(
            spineView,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        setupDrag(controller)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupDrag(controller: SpineController) {
        binding.spineContainer.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> if (controller.isInitialized) {
                    // Same convention as the official spine-android physics sample (y flipped).
                    val flipped = Point(event.x.toInt(), view.height - event.y.toInt())
                    dragPosition = controller.toSkeletonCoordinates(flipped)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragPosition = null
            }
            true
        }
    }

    override fun bindViewModel() = Unit
}
