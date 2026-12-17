# Model 3D cho demo thử đồ

| File | Nguồn | License |
|---|---|---|
| `avatar.glb` | CesiumMan, Khronos glTF-Sample-Assets (https://github.com/KhronosGroup/glTF-Sample-Assets/tree/main/Models/CesiumMan) | CC-BY 4.0, © Cesium (texture có logo Cesium, là nhãn hiệu của Cesium) |
| `outfit_tshirt.glb` | Sinh tự động từ CesiumMan bằng `tools/make_placeholder_outfits.py` | Dẫn xuất từ CesiumMan, CC-BY 4.0 |
| `outfit_satin_suit.glb` | Như trên | Như trên |

Đây là **placeholder** để chứng minh pipeline (cùng skeleton, đổi đồ, PBR + IBL). Không dùng
cho bản phát hành: phải ghi công Cesium nếu giữ lại, và logo Cesium không được dùng thương mại.

## Thay bằng model thật

1. Dựng avatar trong Blender (hoặc mua/tải model có rig), xuất `avatar.glb` gồm mesh + armature + animation.
2. Mỗi bộ đồ: mô hình hoá trên avatar, **Armature modifier trỏ vào CÙNG armature của avatar**,
   weight paint (Data Transfer từ body là nhanh nhất), rồi xuất GLB chứa mesh bộ đồ + armature
   (bỏ tick mesh cơ thể, không cần animation).
3. Không đổi tên bone giữa các file. `SkeletonSync` ghép xương theo tên joint; nếu tên lệch,
   Logcat (tag `DressUpScene`) sẽ báo không khớp joint nào.
4. Vật liệu: Principled BSDF → glTF metallic/roughness. Vải thường metallic = 0, roughness 0.6–0.9;
   satin/lụa roughness 0.2–0.4. Thêm normal map để có nếp vải.
5. Chép file vào thư mục này và sửa danh sách trong `OutfitRepositoryImpl`.

Model miễn phí cùng skeleton để thử thêm: bộ "Ultimate Modular Characters" của Quaternius (CC0),
các phần quần áo dùng chung rig.
