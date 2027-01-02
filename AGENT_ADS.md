# AGENT_ADS.md: gắn quảng cáo

Code Kotlin tuân theo `AGENTS.md`.

## Nguyên tắc

- Mọi lời gọi quảng cáo ở màn chức năng đi qua `com.phamthang.base.core.ads.AdsHelper`. Cần biến thể mới thì mở rộng `AdsHelper`, không gọi SDK trực tiếp từ màn hình.
- Không gắn lại quảng cáo đã có trong `presentation/default_ui` (Splash, Language, Intro, Permission, Welcome Back, Setting). Xem Phụ lục A khi kịch bản nhắc tới các màn này.
- Chuyển màn hoặc mở khóa phải nằm trong callback của quảng cáo, không gọi song song.
- Chép tên key đúng từng ký tự như trong Sheet, kể cả khi Sheet viết sai chính tả (ví dụ `natibe_ad_episode_interval`). Nếu nghi sai, báo người dùng; không tự sửa.
- Mở `AdsHelper.kt` của app để xác nhận chữ ký hàm trước khi gọi. Thư viện quảng cáo là `com.vifarmer.ads.lib`; không dùng lại `com.amazic.library`.
- Luôn gọi `AdsHelper` bằng tham số có tên: thứ tự `adsKey` và `remoteKey` khác nhau giữa các hàm.

## Quy trình

### 1. Đọc kịch bản

Tải `https://docs.google.com/spreadsheets/d/<SHEET_ID>/export?format=xlsx`. Dùng xlsx để có đủ các tab; `format=csv` chỉ trả về một tab. Nếu Sheet không mở công khai, dùng kết nối Google Drive nếu có, không thì nhờ người dùng xuất file. Không đoán nội dung.

| Cột | Dùng để |
| :--- | :--- |
| `No.`, `Màn` | Xác định vị trí và màn hình |
| `New Ad Unit Name` | Tạo `Constants.AdsKey` |
| `Ad Type` | Chọn loại: Open/Appopen, Inter, Native, Reward, Banner, Collapse |
| `Placement` | Vị trí, kích thước, vị trí CTA, và các key phụ (interval, chẵn/lẻ...) |
| `Flow` | Luồng hiển thị, thời gian reload riêng |
| `Remote Config`, `Data type` | Giá trị mặc định (Bật/Tắt) và kiểu (Boolean, Long, String) |
| `Remote Key` | Tạo `Constants.RemoteKeys` |

Bỏ qua dòng đánh dấu hủy (`x`) và dòng thuộc `default_ui` (dấu `` ` ``).

### 2. Đối chiếu và lập danh sách

Với mỗi dòng còn lại, tìm màn hình tương ứng trong code và ghi: quảng cáo, file, trạng thái (đã có / thiếu / khác kịch bản). Hỏi người dùng khi không tìm thấy màn hoặc mô tả có hai cách hiểu; các dòng rõ ràng thì làm luôn.

### 3. Đồng bộ key

1. Thêm key còn thiếu vào `object AdsKey` và `object RemoteKeys` trong `app/src/main/java/com/phamthang/base/core/util/Constants.kt`.
2. Thêm cả key phụ nằm trong `Placement` và `Flow`, ví dụ `inter_ad_episode_interval`, `even_or_odd_inter_next_episode`, `reload_interval_native_dropdown`, `show_ads`.
3. Thêm RemoteKey bật/tắt quảng cáo mới vào `addListTurnOffRemoteKeys()` trong `SplashActivity.kt`. Không thêm key dạng số như interval.

### 4. Gắn vào màn hình

Xem Phụ lục B để lấy mẫu code của loại quảng cáo cần gắn.

| Loại | Hàm | Lưu ý chính |
| :--- | :--- | :--- |
| Banner | `loadBannerAds` | |
| Collapse | `loadCollapseBanner` | Truyền cả `remoteKey` |
| Native | `loadNative`, `loadNativeAll` | Chọn `NativeType` theo `Placement` |
| Interstitial | `loadAndShowInter` | Không gắn ở nút Back, trừ khi kịch bản ghi rõ; không gắn `inter_all` ở Setting |
| Reward | `loadReward`, `showReward`, `showDoubleReward` | Load trước trong `initView()`. Callback chỉ chạy khi người dùng đã nhận thưởng |
| App open | `dismissAppOpen`, `enableAppOpen` | Tắt trước khi mở Intent hệ thống, bật lại ở `onResume()` |

### 5. Kiểm tra

- [ ] Mỗi dòng của kịch bản đã được gắn, hoặc có lý do bỏ qua
- [ ] Mọi `AdsKey`, `RemoteKeys` dùng trong code đều có trong `Constants.kt` và khớp Sheet từng ký tự
- [ ] Key bật/tắt mới đã có trong `addListTurnOffRemoteKeys()`
- [ ] Interval đọc từ Remote Config có giá trị dự phòng, không chia cho 0
- [ ] `AsyncSplash.setDebug(...)` trong `SplashActivity` vẫn là `BuildConfig.DEBUG`
- [ ] Khi remote key tắt hoặc quảng cáo lỗi, người dùng vẫn chuyển được màn và không còn khung trống
- [ ] Không gắn trùng với `default_ui`
- [ ] `./gradlew testDebugUnitTest assembleDebug` chạy qua; nếu không chạy được thì nói rõ

## Báo cáo

Trả về bảng: No., màn, ad key, file đã sửa, trạng thái. Sau bảng, liệt kê dòng bỏ qua kèm lý do và điểm cần người dùng xác nhận.

---

## Phụ lục A: quảng cáo đã gắn sẵn trong `presentation/default_ui`

Không gắn lại; chỉ sửa khi người dùng yêu cầu.

| Màn | Class | Key | Base đã làm |
| :--- | :--- | :--- | :--- |
| Splash | `SplashActivity` | `open_splash`, `inter_splash`, `banner_setting`, `native_language` | Khởi tạo `AsyncSplash`, khai báo `addListTurnOffRemoteKeys()`, đặt `WelcomeBackActivity`. Khi xong thì load `banner_setting` ngay tại Splash, sau đó load trước `native_language` |
| Chọn ngôn ngữ lần đầu | `LanguageStartActivity` | `native_language`, `native_language_2`, `native_click`, `native_intro`, `inter_splash` | Hiện native đôi `NATIVE_LARGE_ABOVE`. Load trước `native_click` trong `initView()`; khi chọn ngôn ngữ thì hiện `native_click` và load trước `native_intro` một lần. Bấm Done thì hiện `inter_splash` |
| Đổi ngôn ngữ | `LanguageSettingActivity` | `banner_setting` | Banner ở đáy, khung `bannerContainerView` |
| Intro | `TutorialActivity`, `IntroAdapter` | `native_intro`, `native_intro_2`, `native_intro_full`, `native_intro_full_2`, `native_intro_full1`, `native_intro_full1_2`, `inter_intro` | `NATIVE_SMALL_ABOVE` ở đáy. Chèn trang native toàn màn giữa nội dung 1 và 2, giữa 3 và 4. Load trước `inter_intro` một lần ở nội dung 2, hiện khi rời Intro, sau hộp thoại đánh giá (lần mở 2, 5, 9) |
| Quyền | `PermissionActivity` | `native_per` | `NATIVE_LARGE_ABOVE`. Tắt quảng cáo resume khi xin quyền, bật lại ở `onResume()` |
| Welcome Back | `WelcomeBackActivity` | `resume_wb` | Load trước rồi hiện quảng cáo resume khi bấm Start. `native_wb` có key nhưng code hiển thị đang bị tắt bằng comment |
| Setting | `SettingActivity` | | Bật lại quảng cáo resume sau 500ms ở `onResume()`. Không gắn `inter_all` |

Ngoài `default_ui`, `HomeActivity` đã gắn sẵn `collapse_banner` ở `collapsible_banner_container_view`.

---

## Phụ lục B: mẫu code qua `AdsHelper`

Tên `binding` dưới đây là ví dụ; dùng đúng ID có trong layout của màn.

### Banner

```kotlin
AdsHelper.loadBannerAds(
    activity = this,
    lifecycleOwner = this,
    frAds = binding.frBanner,
    adsKey = Constants.AdsKey.<ads_key>
)
```

### Collapse

```kotlin
AdsHelper.loadCollapseBanner(
    activity = this,
    lifecycleOwner = this,
    adsKey = Constants.AdsKey.<ads_key>,
    remoteKey = Constants.RemoteKeys.<remote_key>,
    frAds = binding.collapsibleBannerContainerView
)
```

### Native

| `Placement` trong Sheet | `NativeType` | Layout |
| :--- | :--- | :--- |
| Native to, button phía trên | `NATIVE_LARGE_ABOVE` | `native_large_ads_with_button_above.xml` |
| Native to, button phía dưới | `NATIVE_LARGE_BELOW` | `native_large_ads_with_button_bellow.xml` |
| Native nhỏ, button phía trên | `NATIVE_SMALL_ABOVE` | `native_small_ads_with_button_above.xml` |
| Native nhỏ, button phía dưới | `NATIVE_SMALL_BELOW` | `native_small_ads_with_button_bellow.xml` |
| Native dropdown to cuối màn | `NATIVE_DROPDOWN` | `native_large_ads_with_button_bellow_dropdown.xml` |
| Native siêu nhỏ / meta | `null` | `native_small_ads_meta.xml` |

Tên file layout viết `bellow` là đúng như trong base; không đổi.

```kotlin
val nativeManager = AdsHelper.loadNative(
    activity = requireActivity(),
    lifecycleOwner = viewLifecycleOwner,
    frAds = binding.frAds,
    remoteKeyMain = Constants.RemoteKeys.<remote_key>,
    adsKeyMain = Constants.AdsKey.<ads_key>,
    type = NativeType.<TYPE>
)
```

- Trong Activity, dùng `this` cho cả `activity` và `lifecycleOwner`.
- Native đôi: truyền thêm `remoteKeySecondary` và `adsKeySecondary`. Bỏ trống `adsKeyMain` thì hàm dùng `remoteKeyMain` làm ad key.
- `loadNative` tự đổi kiểu ABOVE thành BELOW khi `TechManager` nhận là tech; không tự xử lý lại.
- `loadNative` tự đặt thời gian reload theo `interval_reload_native` và reload khi quay lại màn.
- Cần animation phóng to thu nhỏ cho nút CTA: truyền `isCtaAnimated = true`. Các màn Language, Intro, Permission đã truyền sẵn. Animation chỉ chạy khi remote key `ani_cta_native` bật.
- `loadNativeAll` dùng key `native_all` với kiểu `NATIVE_LARGE_ABOVE`.

### Native dropdown

Ví dụ: `native_home_dropdown`, `native_play_dropdown`, `native_search_dropdown`, `native_continue_watching_dropdown`.

1. Đặt `frAds` ở cuối màn, đè lên nội dung, nằm trên `BottomNav`.
2. Nếu Sheet có key reload riêng (ví dụ `reload_interval_native_dropdown`, tính bằng giây):

   ```kotlin
   val seconds = RemoteConfigHelper.getInstance()
       .get_config_long(context, Constants.RemoteKeys.<interval_key>)
   nativeManager.setIntervalReloadNative(if (seconds > 0) seconds * 1000 else 60_000L)
   ```

3. Không tự gắn sự kiện cho `R.id.icDropDown`: `AdsHelper` đã ẩn khung khi bấm và hiện lại khi quảng cáo mới tải xong.
4. Với kiểu này, `AdsHelper` ghi đè tham số `callBack` truyền vào. Cần callback riêng thì sửa trong `AdsHelper`.
5. Nếu kịch bản yêu cầu reload khi đổi tab: gọi `binding.frAds.visible()` rồi load lại native của tab đó.

Nếu nhiều màn cần interval riêng, thêm tham số vào `AdsHelper.loadNative` thay vì lặp lại ở từng màn.

### Native xen kẽ danh sách hoặc ViewPager

Ví dụ: `native_episode`, `native_home`.

- Chỉ chèn khi `Admob.getInstance().checkCondition(context, Constants.RemoteKeys.<remote_key>)` đúng.
- Với kịch bản "cách n mục đặt 1 native", lấy `n` từ Remote Config và luôn có giá trị dự phòng theo Sheet:

  ```kotlin
  val interval = RemoteConfigHelper.getInstance()
      .get_config_long(context, Constants.RemoteKeys.<interval_key>)
      .takeIf { it > 0 } ?: 3L
  ```

- Vị trí trong adapter lệch so với vị trí dữ liệu sau khi chèn quảng cáo. Quy đổi vị trí ở mọi chỗ xử lý click, cuộn tới mục và lưu tiến độ.

### Interstitial

Ví dụ: `inter_home`, `inter_infor`, `inter_all`.

```kotlin
AdsHelper.loadAndShowInter(
    activity = requireActivity(),
    remoteKey = Constants.RemoteKeys.<remote_key>,
    adsKey = Constants.AdsKey.<ads_key>
) {
    // onNextAction: chuyển màn hoặc mở nội dung tại đây
}
```

Với `inter_all`, `AdsHelper` tự đặt khoảng cách giữa hai lần hiện theo `interval_inter_all`.

Với kịch bản theo interval hoặc chẵn/lẻ: khi chưa tới lượt hiển thị, chạy thẳng hành động tiếp theo.

### Reward

Load trước trong `initView()`:

```kotlin
AdsHelper.loadReward(activity, Constants.AdsKey.<ads_key>, Constants.RemoteKeys.<remote_key>)
```

Nhận thưởng đơn (`reward_episode`, `reward_all`):

```kotlin
AdsHelper.showReward(
    activity = requireActivity(),
    adsKey = Constants.AdsKey.<ads_key>,
    remoteKey = Constants.RemoteKeys.<remote_key>,
    isReloadAfterShow = true
) {
    // Mở khóa hoặc trao thưởng tại đây
}
```

`onNextAction` chỉ chạy khi người dùng đã xem đủ và nhận thưởng. Quảng cáo không tải được thì callback không chạy: hỏi người dùng muốn xử lý thế nào (báo lỗi hay vẫn mở khóa), không tự chọn.

Chọn giữa mở 1 mục và mở tất cả, dùng `com.phamthang.base.core.ui.dialog.DialogReward`:

1. Hiển thị: `DialogReward.newInstance(type = 1).safeShow(childFragmentManager)`.
2. Đăng ký `childFragmentManager.setFragmentResultListener(DialogReward.REQUEST_KEY, viewLifecycleOwner) { _, bundle -> ... }` và đọc `bundle.getString(DialogReward.KEY_ACTION_TYPE)`. Nút xem tất cả chỉ hiện khi `rewarded_all` bật.
3. `DialogReward.ACTION_WATCH` → `AdsHelper.showReward(...)` với key đơn (`rewarded_items`).
4. `DialogReward.ACTION_WATCH_ALL` → `AdsHelper.showDoubleReward(...)` với key mở toàn bộ (`rewarded_all`).

### App open

`BaseBindingActivity.onResume()` đã tự bật quảng cáo resume khi `resume_wb` bật. Màn không được hiện quảng cáo này thì ghi đè `enableAppOpenResume = false`. Hai hàm dưới đây dùng khi cần tắt tạm.

Trước khi mở Intent hệ thống (chia sẻ, trình duyệt, chọn ảnh hoặc file, xin quyền):

```kotlin
AdsHelper.dismissAppOpen(requireActivity())
```

Trong `onResume()` của màn đó:

```kotlin
AdsHelper.enableAppOpen(requireActivity(), viewLifecycleOwner)
```
