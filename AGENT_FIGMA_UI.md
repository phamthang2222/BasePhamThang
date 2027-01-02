# AGENT_FIGMA_UI.md: Figma sang Android XML

## Nguyên tắc

- Lấy số liệu và tài nguyên từ Figma. Không đoán hình icon, không tự viết `pathData`, không để URL tạm của Figma trong code.
- Dùng lại màu, drawable, font, string, style và custom view có sẵn trước khi tạo mới.
- Không hardcode chữ hiển thị; thêm vào `values/strings.xml`. Base có sẵn nhiều bản dịch `values-*`: liệt kê chuỗi mới chưa dịch trong báo cáo.
- Chỉ dựng phần được yêu cầu. Code Kotlin đi kèm tuân theo `AGENTS.md`.

## Quy trình

### 1. Đọc thiết kế

1. Load skill `figma:figma-design-to-code` và làm theo trước khi gọi tool Figma.
2. Lấy `fileKey` và `nodeId` từ link; đổi `node-id=12-34` thành `12:34`. Link không có `node-id` thì hỏi người dùng frame cần dựng.
3. Gọi `get_design_context` với `fileKey`, `nodeId`, `skillNames: "figma-design-to-code"`, `clientLanguages: "kotlin,xml"`, `clientFrameworks: "android"`.
4. Kết quả bị rút gọn thì gọi lại theo từng cụm node con.
5. Chưa có ảnh của node thì gọi `get_screenshot` để đối chiếu.

Nếu không truy cập được Figma, dừng lại và báo người dùng; không dựng theo phỏng đoán.

### 2. Xem project

Mở một màn gần giống trong app để theo cách đặt tên, đơn vị kích thước và cấu trúc. Tìm trong `colors.xml`, `strings.xml`, `drawable/`, `font/` những gì đã có.

### 3. Xuất tài nguyên

Lấy icon, ảnh từ URL của `get_design_context` hoặc từ `download_assets`. Chi tiết chuyển SVG, màu, shape và font: xem Phụ lục.

| Loại | Lưu thành |
| :--- | :--- |
| Icon vector | `drawable/ic_<ten>.xml` |
| Ảnh minh họa, banner | `drawable/img_<ten>.webp` |
| Ảnh nền phức tạp | `drawable/bg_<ten>.webp` |
| Khung bo góc, viền, gradient, nút | `drawable/bg_<ten>.xml` (shape hoặc ripple, không dùng ảnh) |

Tên file viết thường, ngăn cách bằng `_`.

### 4. Dựng layout

- Đổi Auto Layout thành `ConstraintLayout`, `LinearLayout`, `FrameLayout`, hoặc `RecyclerView` kèm `item_*.xml` cho danh sách. Không đặt vị trí tuyệt đối; layout phải co giãn theo màn hình.
- Base dùng cả `dp`/`sp` lẫn `@dimen/_<n>sdp`, `@dimen/_<n>ssp`. Sửa màn có sẵn thì theo đơn vị của màn đó; màn mới thì chọn một kiểu cho cả layout.
- Lớp Activity base chạy toàn màn hình, tràn viền: chừa khoảng trống phía trên cho tai thỏ nếu thiết kế có thanh tiêu đề sát mép.
- Chữ có thể dài hơn thiết kế khi dịch: tránh chiều rộng cố định, đặt `maxLines` và `ellipsize` ở chỗ cần.
- Thêm `android:includeFontPadding="false"` cho `TextView` khi cần khớp khoảng cách dòng.
- Đặt `contentDescription` cho icon bấm được; ảnh trang trí dùng `@null`.

Custom view có sẵn trong `com.phamthang.base.core.ui.component`:

| View | Dùng khi |
| :--- | :--- |
| `GradientStrokeTextView` | Chữ có viền hoặc gradient |
| `EllipsizeTextView` | Tiêu đề cần cắt `...` |
| `MovableText` | Chữ chạy ngang |
| `BottomViewNav` | Thanh tab dưới đáy |
| `LockNestedScrollView` | Vùng cuộn cần khóa cuộn |

ID mà base và quảng cáo dựa vào:

| Thành phần | ID |
| :--- | :--- |
| Nút Back | `icBack` |
| Khung native | `frAds` (`FrameLayout`) |
| Khung banner | `banner_container_view` (`FrameLayout`) |
| Khung collapse banner | `collapsible_banner_container_view` (`FrameLayout`) |

Activity phải có `icBack`: lớp base chỉ xử lý ID này. Thiếu nó thì cả nút Back của hệ thống cũng không hoạt động, trừ khi Activity ghi đè `shouldAllowBackWithoutId()`. ID `iv_back` không được base xử lý.

Chỉ thêm khung quảng cáo khi thiết kế hoặc kịch bản có. Gắn quảng cáo vào khung theo `AGENT_ADS.md`.

### 5. Kiểm tra

- [ ] Mọi icon, ảnh đã nằm trong `res/drawable/`, không còn URL Figma
- [ ] Màu, độ trong suốt, bo góc, viền khớp số liệu Figma
- [ ] Font, cỡ chữ, căn lề, khoảng cách khớp
- [ ] Không có chữ hardcode; không tạo trùng màu, string, drawable đã có
- [ ] `./gradlew assembleDebug` chạy qua; nếu không chạy được thì nói rõ
- [ ] Đã so lại với ảnh chụp Figma. Nếu không xem được giao diện chạy thật, ghi là chưa kiểm tra bằng mắt

## Báo cáo

Liệt kê file đã tạo hoặc sửa, và những điểm khác thiết kế kèm lý do (ví dụ thiếu font, hiệu ứng XML không hỗ trợ).

---

## Phụ lục: chuyển tài nguyên Figma sang Android

### SVG sang Vector Drawable

1. Tải nội dung SVG gốc.
2. Giữ nguyên kích thước và khung: `android:width`, `android:height`, `android:viewportWidth`, `android:viewportHeight`.
3. Chuyển đủ `<path>`, `<g>`, `<defs>`, `<linearGradient>`, `<clipPath>`. Giữ `pathData`, `fillColor`, `fillAlpha`, `strokeColor`, `strokeWidth`, `strokeLineCap`, `strokeLineJoin`, `fillType`.
4. Gradient đặt trong `<aapt:attr name="android:fillColor"><gradient ... /></aapt:attr>` và khai báo `xmlns:aapt="http://schemas.android.com/aapt"` ở thẻ `<vector>`.
5. `<rect>`, `<circle>`, `<ellipse>`, `<line>` không có trong Vector Drawable: đổi thành `<path>` tương đương.
6. Vector Drawable không hỗ trợ bóng đổ, blur, mask và ảnh nhúng. Icon có các hiệu ứng này thì xuất ảnh WebP hoặc PNG.

### Màu

- Màu có độ mờ dùng `#AARRGGBB`, với AA = làm tròn(độ mờ × 255), viết hệ 16:

  | 100% | 80% | 60% | 50% | 40% | 20% | 10% |
  | :-- | :-- | :-- | :-- | :-- | :-- | :-- |
  | FF | CC | 99 | 80 | 66 | 33 | 1A |

- Tìm mã màu trong `colors.xml` trước. Chưa có thì thêm theo tên ngữ nghĩa của dự án (`bg_activity`, `blue_in_app`, `neutral_500`) hoặc `color_<HEX>`.

### Shape

| Figma | XML |
| :--- | :--- |
| `cornerRadius` | `<corners android:radius="...dp" />` |
| `stroke` | `<stroke android:width="...dp" android:color="@color/..." />` |
| `gradient` | `<gradient android:type="linear" android:angle="..." android:startColor="..." android:endColor="..." />` |

`android:angle` chỉ nhận bội số của 45, tính ngược chiều kim đồng hồ: 0 là trái sang phải, 90 là dưới lên trên, 270 là trên xuống dưới. Nút bấm dùng `<ripple>` bọc shape.

### Font

| Figma | 400 | 500 | 600 | 700 | 900 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Poppins | `poppins_regular` | `poppins_medium` | `poppins_semi_bold` | `poppins_bold` | |
| Inter | `inter_24pt_regular` | `inter_24pt_medium` | `inter_24pt_semibold` | `inter_24pt_bold` | |
| Lato | `lato_regular` | `lato_medium` | `lato_semibold` | `lato_bold` | `lato_black` |

Gọi bằng `@font/<tên>`. Kiểm tra file có trong `res/font/` của app. Thiếu font thì báo người dùng; không tự thay bằng font khác.
