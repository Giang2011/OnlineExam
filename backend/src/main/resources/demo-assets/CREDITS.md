# Ảnh minh họa dùng cho dữ liệu mẫu (demo seed)

Các ảnh trong thư mục này được dùng để làm giàu dữ liệu mẫu (`backend/sql_init/demo_seed.sql`),
giúp báo cáo/demo có nội dung trực quan giống thực tế.

| File | Nguồn | Giấy phép |
|---|---|---|
| `quadratic-parabola.png` | [Graph of quadratic function y=x²-3x-4.png](https://commons.wikimedia.org/wiki/File:Graph_of_quadratic_function_y%3Dx%C2%B2-3x-4.png), Pitix | CC0 1.0 |
| `ha-long-bay.jpg` | [Halong Bay in Vietnam.jpg](https://commons.wikimedia.org/wiki/File:Halong_Bay_in_Vietnam.jpg) | Xem trang nguồn |
| `parabola-question.png`, `tangent-derivative.png`, `unit-circle.png`, `ha-long-question.jpg`, `parabola-roots.png`, `tangent-slope.png`, `unit-circle-45.png` | Ảnh ghép/minh họa tạo từ hai ảnh nguồn trên bằng `generate_diagrams.py` / `generate_answer_images.py` | Dẫn xuất từ nguồn CC0 / xem nguồn |

Chạy `python src/main/resources/demo-assets/demo_seed.py` từ thư mục `backend` để copy ảnh
vào `backend/uploads/` và nạp lại toàn bộ database mẫu.
