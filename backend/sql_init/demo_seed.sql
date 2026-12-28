-- ============================================================
-- Demo Seed — Hệ thống Quản lý & Tổ chức Thi Trắc nghiệm
-- Dùng cho báo cáo / demo: dữ liệu sạch, có ảnh minh họa thật
-- (ảnh nằm trong backend/src/main/resources/demo-assets/images,
--  được script demo_seed.py copy sang backend/uploads/ khi chạy).
--
-- Cách chạy (từ thư mục backend):
--   python src/main/resources/demo-assets/demo_seed.py
--
-- Chạy lại sẽ xóa sạch dữ liệu cũ và nạp lại từ đầu (idempotent).
-- Mật khẩu tất cả tài khoản demo: 12345678
-- ============================================================

USE online_exam_db;

SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE paper_exam_scan_question_result_correct_options;
TRUNCATE TABLE paper_exam_scan_question_result_selected_options;
TRUNCATE TABLE paper_exam_scan_question_results;
TRUNCATE TABLE paper_exam_scan_results;
TRUNCATE TABLE paper_exam_answers;
TRUNCATE TABLE paper_exam_questions;
TRUNCATE TABLE paper_exam_chapter_configs;
TRUNCATE TABLE paper_exams;
TRUNCATE TABLE user_answer_selections;
TRUNCATE TABLE user_answers;
TRUNCATE TABLE results;
TRUNCATE TABLE exam_sessions;
TRUNCATE TABLE exam_participants;
TRUNCATE TABLE exam_variant_answers;
TRUNCATE TABLE exam_variant_questions;
TRUNCATE TABLE exam_variants;
TRUNCATE TABLE exam_chapter_configs;
TRUNCATE TABLE exams;
TRUNCATE TABLE answers;
TRUNCATE TABLE questions;
TRUNCATE TABLE chapters;
TRUNCATE TABLE subjects;
TRUNCATE TABLE spring_session_attributes;
TRUNCATE TABLE spring_session;
TRUNCATE TABLE users;
SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================
-- 1. Tài khoản (BCrypt của "12345678", verified bằng BCryptPasswordEncoder)
-- ============================================================
INSERT INTO users (id, username, name, student_id, password, role, deleted) VALUES
 (1, 'admin',       'Nguyễn Văn Quản Trị', NULL,     '$2a$10$KExk.RByORF31Y3EGAwFvuNsidRqBDEbRSBKbSTR.2gsPNZ/3O0R6', 'ADMIN',   0),
 (2, 'gv.nguyen',   'Nguyễn Thị Hương',    NULL,     '$2a$10$KExk.RByORF31Y3EGAwFvuNsidRqBDEbRSBKbSTR.2gsPNZ/3O0R6', 'TEACHER', 0),
 (3, 'gv.tran',     'Trần Đức Minh',       NULL,     '$2a$10$KExk.RByORF31Y3EGAwFvuNsidRqBDEbRSBKbSTR.2gsPNZ/3O0R6', 'TEACHER', 0),
 (4, 'hs.20250001', 'Nguyễn Minh Anh',     '20250001', '$2a$10$KExk.RByORF31Y3EGAwFvuNsidRqBDEbRSBKbSTR.2gsPNZ/3O0R6', 'STUDENT', 0),
 (5, 'hs.20250002', 'Trần Thùy Linh',      '20250002', '$2a$10$KExk.RByORF31Y3EGAwFvuNsidRqBDEbRSBKbSTR.2gsPNZ/3O0R6', 'STUDENT', 0),
 (6, 'hs.20250003', 'Lê Hoàng Nam',        '20250003', '$2a$10$KExk.RByORF31Y3EGAwFvuNsidRqBDEbRSBKbSTR.2gsPNZ/3O0R6', 'STUDENT', 0),
 (7, 'hs.20250004', 'Phạm Gia Bảo',        '20250004', '$2a$10$KExk.RByORF31Y3EGAwFvuNsidRqBDEbRSBKbSTR.2gsPNZ/3O0R6', 'STUDENT', 0),
 (8, 'hs.20250005', 'Võ Ngọc Khánh',       '20250005', '$2a$10$KExk.RByORF31Y3EGAwFvuNsidRqBDEbRSBKbSTR.2gsPNZ/3O0R6', 'STUDENT', 0),
 (9, 'hs.20250006', 'Đặng Quốc Việt',      '20250006', '$2a$10$KExk.RByORF31Y3EGAwFvuNsidRqBDEbRSBKbSTR.2gsPNZ/3O0R6', 'STUDENT', 0),
 (10,'hs.20250007', 'Bùi Thanh Trà',       '20250007', '$2a$10$KExk.RByORF31Y3EGAwFvuNsidRqBDEbRSBKbSTR.2gsPNZ/3O0R6', 'STUDENT', 0),
 (11,'hs.20250008', 'Đỗ Hải Đăng',         '20250008', '$2a$10$KExk.RByORF31Y3EGAwFvuNsidRqBDEbRSBKbSTR.2gsPNZ/3O0R6', 'STUDENT', 0),
 (12,'hs.20250009', 'Ngô Thị Mỹ Duyên',    '20250009', '$2a$10$KExk.RByORF31Y3EGAwFvuNsidRqBDEbRSBKbSTR.2gsPNZ/3O0R6', 'STUDENT', 0),
 (13,'hs.20250010', 'Hoàng Xuân Trường',   '20250010', '$2a$10$KExk.RByORF31Y3EGAwFvuNsidRqBDEbRSBKbSTR.2gsPNZ/3O0R6', 'STUDENT', 0);

-- ============================================================
-- 2. Môn học & Chương
-- ============================================================
INSERT INTO subjects (id, name, deleted) VALUES
 (1, 'Toán 12',        0),
 (2, 'Vật lý 12',      0),
 (3, 'Tiếng Anh',      0),
 (4, 'Lịch sử',        0);

INSERT INTO chapters (id, subject_id, name, deleted) VALUES
 (1, 1, 'Chương 1 - Hàm số, đạo hàm và ứng dụng', 0),
 (2, 1, 'Chương 2 - Hàm số lượng giác',           0),
 (3, 1, 'Chương 3 - Phương trình và bất phương trình', 0),
 (4, 2, 'Chương 1 - Điện học',                    0),
 (5, 2, 'Chương 2 - Từ trường và cảm ứng điện từ', 0),
 (6, 3, 'Unit 1 - Getting Started',               0),
 (7, 3, 'Unit 2 - Languages',                     0),
 (8, 4, 'Chương 1 - Lịch sử Việt Nam (1858-1919)', 0);

-- ============================================================
-- 3. Ngân hàng câu hỏi — 32 câu (có ảnh minh họa thật)
--    Mã màu: ảnh câu hỏi / ảnh đáp án trỏ tới /uploads/questions/...
--    và /uploads/answers/...
-- ============================================================
INSERT INTO questions (id, content, image_url, subject_id, chapter_id, created_at, deleted) VALUES
-- Toán 12 - Chương 1 (8 câu)
(1, 'Đạo hàm của hàm số y = x³ - 3x + 2 tại điểm x = 1 bằng bao nhiêu?', NULL, 1, 1, '2026-12-01 08:00:00', 0),
(2, 'Hàm số y = x² - 3x - 4 cắt trục hoành tại hai điểm nào? Xem đồ thị bên dưới:', '/uploads/questions/parabola-question.png', 1, 1, '2026-12-01 08:05:00', 0),
(3, 'Cho đồ thị hàm số y = x² và tiếp tuyến tại điểm T(1; 1) như hình. Hệ số góc của tiếp tuyến là:', '/uploads/questions/tangent-derivative.png', 1, 1, '2026-12-01 08:10:00', 0),
(4, 'Hàm số nào sau đây có đạo hàm y'' = 2x + 1?', NULL, 1, 1, '2026-12-01 08:15:00', 0),
(5, 'Điểm cực tiểu của hàm số y = x² - 4x + 5 là:', NULL, 1, 1, '2026-12-01 08:20:00', 0),
(6, 'Đạo hàm của hàm số y = sin x là:', NULL, 1, 1, '2026-12-01 08:25:00', 0),
(7, 'Hàm số y = x³ - 3x có bao nhiêu điểm cực trị?', NULL, 1, 1, '2026-12-01 08:30:00', 0),
(8, 'Tiếp tuyến của hàm số y = √x tại x = 4 có phương trình nào?', NULL, 1, 1, '2026-12-01 08:35:00', 0),
-- Toán 12 - Chương 2 (8 câu)
(9, 'Trên đường tròn đơn vị, điểm M(cos t; sin t) ứng với góc t = 45°. Giá trị sin t bằng:', '/uploads/questions/unit-circle.png', 1, 2, '2026-12-02 08:00:00', 0),
(10, 'Giá trị của biểu thức sin²x + cos²x bằng bao nhiêu?', NULL, 1, 2, '2026-12-02 08:05:00', 0),
(11, 'Chu kỳ của hàm số y = sin 2x là:', NULL, 1, 2, '2026-12-02 08:10:00', 0),
(12, 'Giá trị lớn nhất của hàm số y = 3sin x + 1 là:', NULL, 1, 2, '2026-12-02 08:15:00', 0),
(13, 'Đẳng thức nào sau đây đúng với mọi x?', NULL, 1, 2, '2026-12-02 08:20:00', 0),
(14, 'cos(π/3) bằng:', NULL, 1, 2, '2026-12-02 08:25:00', 0),
(15, 'Hàm số y = tan x xác định khi nào?', NULL, 1, 2, '2026-12-02 08:30:00', 0),
(16, 'Phương trình sin x = 1/2 có nghiệm tổng quát là:', NULL, 1, 2, '2026-12-02 08:35:00', 0),
-- Toán 12 - Chương 3 (4 câu, có câu nhiều đáp án đúng)
(17, 'Phương trình x² - 5x + 6 = 0 có những nghiệm nào? (Chọn tất cả đáp án đúng)', NULL, 1, 3, '2026-12-03 08:00:00', 0),
(18, 'Tập nghiệm của bất phương trình 2x - 4 > 0 là:', NULL, 1, 3, '2026-12-03 08:05:00', 0),
(19, 'Những số nào sau đây là căn của phương trình x² = 9? (Chọn tất cả đáp án đúng)', NULL, 1, 3, '2026-12-03 08:10:00', 0),
(20, 'Phương trình log₂x = 3 có nghiệm:', NULL, 1, 3, '2026-12-03 08:15:00', 0),
-- Vật lý 12 - Chương 1 (4 câu)
(21, 'Đơn vị đo cường độ dòng điện trong hệ SI là:', NULL, 2, 4, '2026-12-04 08:00:00', 0),
(22, 'Điện trở của dây dẫn tỉ lệ thuận với đại lượng nào (nhiệt độ không đổi)?', NULL, 2, 4, '2026-12-04 08:05:00', 0),
(23, 'Công thức tính công suất điện tiêu thụ của một điện trở là:', NULL, 2, 4, '2026-12-04 08:10:00', 0),
(24, 'Hai điện trở 2Ω và 3Ω mắc nối tiếp có điện trở tương đương:', NULL, 2, 4, '2026-12-04 08:15:00', 0),
-- Vật lý 12 - Chương 2 (4 câu)
(25, 'Từ thông qua một vòng dẫn dẹt tỉ lệ với:', NULL, 2, 5, '2026-12-05 08:00:00', 0),
(26, 'Hiện tượng cảm ứng điện từ xảy ra khi:', NULL, 2, 5, '2026-12-05 08:05:00', 0),
(27, 'Đơn vị đo cảm ứng từ là:', NULL, 2, 5, '2026-12-05 08:10:00', 0),
(28, 'Chiều của dòng điện cảm ứng tuân theo định luật nào?', NULL, 2, 5, '2026-12-05 08:15:00', 0),
-- Tiếng Anh - Unit 1 & 2 (4 câu)
(29, 'Choose the correct word: "She _____ to school every day."', NULL, 3, 6, '2026-12-06 08:00:00', 0),
(30, 'What is the past simple form of "go"?', NULL, 3, 6, '2026-12-06 08:05:00', 0),
(31, 'Choose the correct preposition: "I am interested _____ English."', NULL, 3, 7, '2026-12-06 08:10:00', 0),
(32, 'Which word is a countable noun?', NULL, 3, 7, '2026-12-06 08:15:00', 0);

-- Ảnh đáp án minh họa (đáp án dạng ảnh cho câu 2, 3, 9)
INSERT INTO answers (id, question_id, content, image_url, is_correct, deleted) VALUES
-- Q1
(1, 1, '0', NULL, 0, 0), (2, 1, '1', NULL, 0, 0),
(3, 1, '2', NULL, 0, 0), (4, 1, '3', NULL, 1, 0),
-- Q2 (đồ thị parabol)
(5, 2, 'x = -1 và x = 4', NULL, 1, 0),
(6, 2, 'x = 1 và x = -4', NULL, 0, 0),
(7, 2, 'x = 2 và x = -2', NULL, 0, 0),
(8, 2, 'x = 0 và x = 3', NULL, 0, 0),
-- Q3 (tiếp tuyến, có ảnh đáp án)
(9,  3, 'Hệ số góc bằng 1', NULL, 0, 0),
(10, 3, 'Hệ số góc bằng 2', NULL, 1, 0),
(11, 3, 'Hệ số góc bằng -2', NULL, 0, 0),
(12, 3, 'Hệ số góc bằng 0', NULL, 0, 0),
-- Q4
(13, 4, 'y = x² + x', NULL, 1, 0),
(14, 4, 'y = 2x + 1', NULL, 0, 0),
(15, 4, 'y = x² + 2x + 1', NULL, 0, 0),
(16, 4, 'y = x³ + x²', NULL, 0, 0),
-- Q5
(17, 5, '(1; 2)', NULL, 0, 0), (18, 5, '(2; 1)', NULL, 1, 0),
(19, 5, '(2; 5)', NULL, 0, 0), (20, 5, '(-2; 1)', NULL, 0, 0),
-- Q6
(21, 6, 'cos x', NULL, 1, 0), (22, 6, '-sin x', NULL, 0, 0),
(23, 6, 'tan x', NULL, 0, 0), (24, 6, '-cos x', NULL, 0, 0),
-- Q7
(25, 7, '0 điểm cực trị', NULL, 0, 0), (26, 7, '1 điểm cực trị', NULL, 0, 0),
(27, 7, '2 điểm cực trị', NULL, 1, 0), (28, 7, '3 điểm cực trị', NULL, 0, 0),
-- Q8
(29, 8, 'y = x/4 + 1', NULL, 1, 0), (30, 8, 'y = 4x - 14', NULL, 0, 0),
(31, 8, 'y = x/2 + 2', NULL, 0, 0), (32, 8, 'y = 2x - 6', NULL, 0, 0),
-- Q9 (đường tròn đơn vị)
(33, 9, '1/2', NULL, 0, 0),
(34, 9, '√2/2', NULL, 1, 0),
(35, 9, '√3/2', NULL, 0, 0),
(36, 9, '1', NULL, 0, 0),
-- Q10
(37, 10, '0', NULL, 0, 0), (38, 10, '1', NULL, 1, 0),
(39, 10, '2', NULL, 0, 0), (40, 10, 'sin 2x', NULL, 0, 0),
-- Q11
(41, 11, 'π', NULL, 0, 0), (42, 11, '2π', NULL, 0, 0),
(43, 11, 'π/2', NULL, 1, 0), (44, 11, '4π', NULL, 0, 0),
-- Q12
(45, 12, '1', NULL, 0, 0), (46, 12, '3', NULL, 0, 0),
(47, 12, '4', NULL, 1, 0), (48, 12, '5', NULL, 0, 0),
-- Q13
(49, 13, 'tan x = sin x / cos x', NULL, 1, 0),
(50, 13, 'sin(x + y) = sin x + sin y', NULL, 0, 0),
(51, 13, 'cos 2x = 2cos²x + 1', NULL, 0, 0),
(52, 13, 'sin(-x) = sin x', NULL, 0, 0),
-- Q14
(53, 14, '1/2', NULL, 1, 0), (54, 14, '√2/2', NULL, 0, 0),
(55, 14, '√3/2', NULL, 0, 0), (56, 14, '0', NULL, 0, 0),
-- Q15
(57, 15, 'x ≠ kπ, k ∈ ℤ', NULL, 0, 0),
(58, 15, 'x ≠ π/2 + kπ, k ∈ ℤ', NULL, 1, 0),
(59, 15, 'x ≥ 0', NULL, 0, 0),
(60, 15, 'Mọi x thực', NULL, 0, 0),
-- Q16
(61, 16, 'x = π/6 + k2π', NULL, 0, 0),
(62, 16, 'x = π/6 + k2π hoặc x = 5π/6 + k2π', NULL, 1, 0),
(63, 16, 'x = π/3 + k2π', NULL, 0, 0),
(64, 16, 'x = ±π/6 + kπ', NULL, 0, 0),
-- Q17 (nhiều đáp án đúng)
(65, 17, 'x = 2', NULL, 1, 0), (66, 17, 'x = 3', NULL, 1, 0),
(67, 17, 'x = -2', NULL, 0, 0), (68, 17, 'x = 1', NULL, 0, 0),
-- Q18
(69, 18, 'x > 0', NULL, 0, 0), (70, 18, 'x > 2', NULL, 1, 0),
(71, 18, 'x < 2', NULL, 0, 0), (72, 18, 'x ≥ 2', NULL, 0, 0),
-- Q19 (nhiều đáp án đúng)
(73, 19, '3', NULL, 1, 0), (74, 19, '-3', NULL, 1, 0),
(75, 19, '9', NULL, 0, 0), (76, 19, '0', NULL, 0, 0),
-- Q20
(77, 20, '6', NULL, 0, 0), (78, 20, '8', NULL, 1, 0),
(79, 20, '9', NULL, 0, 0), (80, 20, '4', NULL, 0, 0),
-- Q21..Q28 Vật lý
(81, 21, 'Ampere (A)', NULL, 1, 0), (82, 21, 'Volt (V)', NULL, 0, 0),
(83, 21, 'Ohm (Ω)', NULL, 0, 0), (84, 21, 'Watt (W)', NULL, 0, 0),
(85, 22, 'Chiều dài dây dẫn', NULL, 1, 0), (86, 22, 'Tiết diện dây dẫn', NULL, 0, 0),
(87, 22, 'Hiệu điện thế', NULL, 0, 0), (88, 22, 'Cường độ dòng điện', NULL, 0, 0),
(89, 23, 'P = U.I', NULL, 1, 0), (90, 23, 'P = R/U', NULL, 0, 0),
(91, 23, 'P = I/R', NULL, 0, 0), (92, 23, 'P = U/R', NULL, 0, 0),
(93, 24, '1 Ω', NULL, 0, 0), (94, 24, '5 Ω', NULL, 1, 0),
(95, 24, '6 Ω', NULL, 0, 0), (96, 24, '1,2 Ω', NULL, 0, 0),
(97, 25, 'Cảm ứng từ và diện tích vòng dẫn', NULL, 1, 0),
(98, 25, 'Điện trở và cường độ dòng điện', NULL, 0, 0),
(99, 25, 'Khối lượng và vận tốc', NULL, 0, 0),
(100,25, 'Nhiệt độ và áp suất', NULL, 0, 0),
(101,26, 'Từ thông qua vòng dẫn thay đổi', NULL, 1, 0),
(102,26, 'Điện trở vòng dẫn không đổi', NULL, 0, 0),
(103,26, 'Vòng dẫn đặt trong từ trường đều không đổi', NULL, 0, 0),
(104,26, 'Cường độ dòng điện không đổi', NULL, 0, 0),
(105,27, 'Tesla (T)', NULL, 1, 0), (106, 27, 'Weber (Wb)', NULL, 0, 0),
(107,27, 'Ampere (A)', NULL, 0, 0), (108, 27, 'Henry (H)', NULL, 0, 0),
(109,28, 'Định luật Lenz', NULL, 1, 0), (110, 28, 'Định luật Ohm', NULL, 0, 0),
(111,28, 'Định luật Newton', NULL, 0, 0), (112, 28, 'Định luật Coulomb', NULL, 0, 0),
-- Q29..Q32 Tiếng Anh
(113,29, 'go', NULL, 0, 0), (114, 29, 'goes', NULL, 1, 0),
(115,29, 'going', NULL, 0, 0), (116, 29, 'went', NULL, 0, 0),
(117,30, 'goed', NULL, 0, 0), (118, 30, 'gone', NULL, 0, 0),
(119,30, 'went', NULL, 1, 0), (120, 30, 'go', NULL, 0, 0),
(121,31, 'in', NULL, 0, 0), (122, 31, 'on', NULL, 0, 0),
(123,31, 'at', NULL, 0, 0), (124, 31, 'in', NULL, 1, 0),
(125,32, 'water', NULL, 0, 0), (126, 32, 'advice', NULL, 0, 0),
(127,32, 'book', NULL, 1, 0), (128, 32, 'information', NULL, 0, 0);

-- Sửa lại 3 ảnh đáp án (cho câu 3, 9) để demo tính năng ảnh trên đáp án
UPDATE answers SET image_url = '/uploads/answers/tangent-slope.png' WHERE id = 10;
UPDATE answers SET image_url = '/uploads/answers/unit-circle-45.png' WHERE id = 34;
UPDATE answers SET image_url = '/uploads/answers/parabola-roots.png' WHERE id = 5;
