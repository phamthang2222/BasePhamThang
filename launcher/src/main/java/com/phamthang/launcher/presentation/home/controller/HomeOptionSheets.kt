package com.phamthang.launcher.presentation.home.controller

import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ActivityLauncherBinding
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.PageTransition
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.presentation.home.state.LauncherUiState
import com.phamthang.launcher.presentation.home.LauncherViewModel
import com.phamthang.launcher.presentation.home.homewidget.HomeWidgetViews
import com.phamthang.launcher.presentation.home.homewidget.WidgetSnapshot
import com.phamthang.launcher.presentation.common.nameRes
import com.phamthang.launcher.presentation.home.options.GlassOptionSheet
import com.phamthang.launcher.presentation.home.options.GridPreviewView
import com.phamthang.launcher.presentation.home.options.TransitionPreviewView
import com.phamthang.launcher.presentation.home.wallpaper.WallpaperPickerPanel

/**
 * Các bảng chọn trượt lên từ đáy màn hình ở chế độ sửa: lưới, hiệu ứng chuyển trang, thêm widget, hình nền.
 * Bảng chỉ thu lựa chọn; việc đổi và lưu do [LauncherViewModel] làm.
 *
 * Phải tạo trong onCreate vì có đăng ký Photo Picker.
 */
internal class HomeOptionSheets(
    private val activity: ComponentActivity,
    private val binding: ActivityLauncherBinding,
    private val viewModel: LauncherViewModel,
    private val optionSheet: GlassOptionSheet,
    private val wallpaperPicker: WallpaperPickerPanel,
    private val pager: HomePagerController,
    private val widgetData: WidgetDataController,
    private val externalApps: ExternalAppLauncher,
    private val currentState: () -> LauncherUiState.Ready?,
    private val widgetSnapshot: () -> WidgetSnapshot,
) {
    private val resources = activity.resources

    /** Phần đáy bị thanh điều hướng che, bảng phải chừa ra. */
    private val bottomInset: Int get() = binding.homeContent.paddingBottom

    /** Photo Picker hệ thống: không cần quyền đọc ảnh. */
    private val pickWallpaperPhoto =
        activity.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                viewModel.applyWallpaperImage(uri, binding.rootLauncher.width, binding.rootLauncher.height)
            }
        }

    /** Bảng chọn lưới: mỗi lựa chọn là hình thu nhỏ màn Home với số cột, số hàng tương ứng. */
    fun showGridPicker() {
        val current = currentState()?.layout?.grid ?: return
        optionSheet.show(
            title = activity.getString(R.string.launcher_grid),
            hint = activity.getString(R.string.launcher_grid_hint),
            bottomInset = bottomInset,
            options = GridSize.OPTIONS.map { grid ->
                GlassOptionSheet.Option(
                    id = grid.id,
                    label = activity.getString(R.string.launcher_grid_option, grid.columns, grid.rows),
                    previewWidth = resources.getDimensionPixelSize(R.dimen.launcher_option_preview_width),
                    previewHeight = resources.getDimensionPixelSize(R.dimen.launcher_option_preview_height),
                    selected = grid == current,
                    createPreview = { context -> GridPreviewView(context, grid) },
                )
            },
            onSelect = { option -> viewModel.changeGrid(GridSize.fromId(option.id)) },
        )
    }

    /** Bảng chọn hiệu ứng: mỗi ô tự chạy thử hiệu ứng; chọn xong thì chạy thử thêm một lần trên màn Home thật. */
    fun showTransitionPicker() {
        val state = currentState() ?: return
        val current = state.settings.transition
        val grid = state.layout.grid
        optionSheet.show(
            title = activity.getString(R.string.launcher_transition),
            hint = activity.getString(R.string.launcher_transition_hint),
            bottomInset = bottomInset,
            options = PageTransition.entries.map { transition ->
                GlassOptionSheet.Option(
                    id = transition.name,
                    label = activity.getString(transition.nameRes),
                    previewWidth = resources.getDimensionPixelSize(R.dimen.launcher_option_preview_width),
                    previewHeight = resources.getDimensionPixelSize(R.dimen.launcher_option_preview_height),
                    selected = transition == current,
                    createPreview = { context -> TransitionPreviewView(context, transition, grid) },
                )
            },
            onSelect = { option ->
                viewModel.setPageTransition(PageTransition.fromId(option.id))
                pager.previewTransition()
            },
        )
    }

    /** Bảng Thêm widget: chọn cỡ Nhỏ / Vừa / Lớn, mỗi loại có bản xem trước với dữ liệu thật. */
    fun showWidgetGallery() {
        val sizes = listOf(WidgetSize.SMALL, WidgetSize.MEDIUM, WidgetSize.LARGE)
        val snapshot = widgetSnapshot()
        optionSheet.show(
            title = activity.getString(R.string.launcher_widget_add),
            hint = activity.getString(R.string.launcher_widget_add_hint),
            bottomInset = bottomInset,
            options = emptyList(),
            onSelect = { option -> addWidgetFromOption(option.id) },
            segments = GlassOptionSheet.Segments(
                labels = listOf(
                    activity.getString(R.string.launcher_widget_size_small),
                    activity.getString(R.string.launcher_widget_size_medium),
                    activity.getString(R.string.launcher_widget_size_large),
                ),
                selected = 0,
                optionsFor = { index -> widgetOptions(sizes[index], snapshot) },
            ),
        )
    }

    /** Bảng hình nền: hình có sẵn hoặc ảnh trong máy, đặt luôn làm hình nền hệ thống. */
    fun showWallpaperPicker() {
        wallpaperPicker.show(
            bottomInset = bottomInset,
            onPreset = { preset ->
                viewModel.applyWallpaperPreset(preset, binding.rootLauncher.width, binding.rootLauncher.height)
            },
            onPickPhoto = {
                runCatching {
                    pickWallpaperPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }.onFailure { externalApps.showToast(R.string.launcher_settings_failed) }
            },
        )
    }

    /** Mỗi loại widget ở cỡ [size] là một lựa chọn; id gồm loại và cỡ, ví dụ "clock:SMALL". */
    private fun widgetOptions(size: WidgetSize, snapshot: WidgetSnapshot): List<GlassOptionSheet.Option> {
        val width = resources.getDimensionPixelSize(
            when (size) {
                WidgetSize.SMALL -> R.dimen.launcher_widget_preview_small
                WidgetSize.MEDIUM -> R.dimen.launcher_widget_preview_medium_width
                WidgetSize.LARGE -> R.dimen.launcher_widget_preview_large
            }
        )
        val height = (width * HomeWidgetViews.aspectOf(size)).toInt()
        return WidgetKind.entries.map { kind ->
            GlassOptionSheet.Option(
                id = "${kind.id}$WIDGET_OPTION_SEPARATOR${size.name}",
                label = activity.getString(HomeWidgetViews.nameRes(kind)),
                previewWidth = width,
                previewHeight = height,
                createPreview = { context -> HomeWidgetViews.createPreviewCard(context, kind, size, snapshot) },
            )
        }
    }

    /** Thêm widget vừa chọn vào trang đang xem (đang ở Thư viện thì về trang Home cuối). */
    private fun addWidgetFromOption(optionId: String) {
        val kind = WidgetKind.fromId(optionId.substringBefore(WIDGET_OPTION_SEPARATOR)) ?: return
        val sizeName = optionId.substringAfter(WIDGET_OPTION_SEPARATOR)
        val size = WidgetSize.entries.firstOrNull { it.name == sizeName } ?: WidgetSize.SMALL
        val lastPage = ((currentState()?.layout?.pages?.size ?: 1) - 1).coerceAtLeast(0)
        val page = pager.currentPage.coerceIn(0, lastPage)
        if (page != pager.currentPage) pager.showPage(page)
        viewModel.addWidget(kind, size, page)
        widgetData.requestMissingData(kind)
    }

    private companion object {
        const val WIDGET_OPTION_SEPARATOR = ':'
    }
}
