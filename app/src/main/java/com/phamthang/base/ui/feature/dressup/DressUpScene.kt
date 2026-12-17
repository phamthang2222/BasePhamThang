package com.phamthang.base.ui.feature.dressup

import android.util.Log
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.github.sceneview.SceneView
import io.github.sceneview.math.Position
import io.github.sceneview.model.ModelInstance
import io.github.sceneview.rememberCameraManipulator
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberEnvironment
import io.github.sceneview.rememberEnvironmentLoader
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.rememberModelLoader

private const val TAG = "DressUpScene"

// IBL + skybox trung tính có sẵn trong AAR của SceneView (đã prefilter bằng cmgen).
// Muốn đổi môi trường: thêm file KTX của bạn vào assets/environments/ và đổi 2 hằng số này.
private const val ENV_IBL = "environments/neutral/neutral_ibl.ktx"
private const val ENV_SKYBOX = "environments/neutral/neutral_skybox.ktx"

/**
 * Vùng 3D duy nhất dùng Compose. Toàn bộ UI còn lại là XML (xem activity_dress_up.xml).
 *
 * - PBR: vật liệu glTF metallic/roughness được Filament render trực tiếp.
 * - IBL: environment KTX ở trên + main light + fill light mặc định của SceneView.
 * - Camera orbit: kéo 1 ngón xoay, pinch để zoom.
 */
@Composable
fun DressUpScene(
    state: DressUpUiState,
    modifier: Modifier = Modifier,
    onLoadingChanged: (Boolean) -> Unit = {}
) {
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val environmentLoader = rememberEnvironmentLoader(engine)
    val environment = rememberEnvironment(environmentLoader) {
        environmentLoader.createKTX1Environment(
            iblAssetFile = ENV_IBL,
            skyboxAssetFile = ENV_SKYBOX
        )
    }

    val avatar: ModelInstance? = rememberModelInstance(
        modelLoader = modelLoader,
        assetFileLocation = state.avatarAssetPath
    )

    // Demo chỉ có 2 bộ nên preload hết, đổi đồ = bật/tắt isVisible (tức thì, không giật).
    // Khi catalog lớn: chỉ load bộ đang chọn (+ cache vài bộ gần nhất) để tiết kiệm RAM/GPU.
    val outfits: Map<String, ModelInstance?> = state.outfits.associate { outfit ->
        key(outfit.id) {
            outfit.id to rememberModelInstance(
                modelLoader = modelLoader,
                assetFileLocation = outfit.assetPath
            )
        }
    }
    val selectedOutfit = state.selectedOutfitId?.let { outfits[it] }

    val skeletonSync = remember(avatar, selectedOutfit) {
        if (avatar != null && selectedOutfit != null) {
            SkeletonSync(engine, avatar, selectedOutfit).also {
                if (it.matchedJointCount == 0) {
                    Log.w(TAG, "Outfit has no joint matching the avatar skeleton (check joint names)")
                }
            }
        } else {
            null
        }
    }

    val isLoading = avatar == null || (state.selectedOutfitId != null && selectedOutfit == null)
    LaunchedEffect(isLoading) { onLoadingChanged(isLoading) }

    SceneView(
        modifier = modifier.fillMaxSize(),
        engine = engine,
        modelLoader = modelLoader,
        environmentLoader = environmentLoader,
        environment = environment,
        cameraManipulator = rememberCameraManipulator(
            orbitHomePosition = Position(x = 0f, y = 0.2f, z = 3.0f),
            targetPosition = Position(x = 0f, y = 0f, z = 0f)
        ),
        // Chạy sau khi ModelNode đã áp animation cho avatar, ngay trước khi render.
        onFrame = { skeletonSync?.apply() }
    ) {
        avatar?.let { instance ->
            ModelNode(modelInstance = instance, autoAnimate = true)
        }
        // Avatar và quần áo KHÔNG dùng scaleToUnits/centerOrigin: hai thứ này tính theo
        // bounding box riêng của từng file nên sẽ làm lệch quần áo khỏi người.
        // Giữ cùng position/rotation/scale cho mọi ModelNode.
        outfits.forEach { (id, instance) ->
            key(id) {
                if (instance != null) {
                    ModelNode(
                        modelInstance = instance,
                        autoAnimate = false,
                        isVisible = id == state.selectedOutfitId
                    )
                }
            }
        }
    }
}
