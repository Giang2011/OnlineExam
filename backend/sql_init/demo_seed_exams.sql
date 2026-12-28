-- ============================================================
-- Demo Seed — Phần 2: Kỳ thi Online, Đề giấy, Phiên thi, Kết quả
-- Chạy sau demo_seed.sql (hoặc chạy qua demo_seed.py để làm cả 2 phần).
-- ============================================================

USE online_exam_db;

-- ============================================================
-- 1. Kỳ thi Online (3 kỳ thi)
-- ============================================================
INSERT INTO exams (id, title, subject_id, duration, total_questions, total_variants, max_attempts, start_time, end_time, deleted) VALUES
 (1, 'Kiểm tra 15 phút: Đạo hàm và tiếp tuyến', 1, 15, 4, 2, 1, '2026-12-10 00:00:00', '2027-01-15 17:00:00', 0),
 (2, 'Giữa kỳ I: Hàm số & Lượng giác',          1, 45, 10, 3, 1, '2026-12-10 00:00:00', '2027-01-15 17:00:00', 0),
 (3, 'Kiểm tra 15 phút: Điện học cơ bản',       2, 15, 4, 2, 1, '2026-12-15 00:00:00', '2027-01-20 17:00:00', 0);

INSERT INTO exam_chapter_configs (id, exam_id, chapter_id, question_count) VALUES
 (1, 1, 1, 4),
 (2, 2, 1, 4),
 (3, 2, 2, 4),
 (4, 2, 3, 2),
 (5, 3, 4, 4);

-- ============================================================
-- 2. Đề Variant (đã tráo sẵn, có snapshot đầy đủ)
--    Exam 1: 2 variant × 4 câu (chương 1, id 1..4)
--    Exam 2: 3 variant × 10 câu (chương 1 id 1..4, chương 2 id 9..12, chương 3 id 17,19)
--    Exam 3: 2 variant × 4 câu (chương 4, id 21..24)
--    Variant question id = 100*variant_id + orderIndex
--    Variant answer  id = 10000*variant_question_id + orderIndex
-- ============================================================
INSERT INTO exam_variants (id, exam_id, variant_order, is_original) VALUES
 (1, 1, 0, 1), (2, 1, 1, 0),
 (3, 2, 0, 1), (4, 2, 1, 0), (5, 2, 2, 0),
 (6, 3, 0, 1), (7, 3, 1, 0);

-- Snapshot nội dung câu hỏi & đáp án lấy trực tiếp từ bảng gốc
INSERT INTO exam_variant_questions
    (id, variant_id, question_id, order_index, content_snapshot, image_url_snapshot, multi_choice_snapshot)
SELECT 100*v.id + qn.ord, v.id, q.id, qn.ord, q.content, q.image_url,
       (SELECT COUNT(*) > 1 FROM answers a WHERE a.question_id = q.id AND a.is_correct = 1)
FROM exam_variants v
JOIN (
    SELECT 1 vid, 1 ord, 1 qid UNION ALL SELECT 1,2,2 UNION ALL SELECT 1,3,3 UNION ALL SELECT 1,4,4
    UNION ALL SELECT 2,1,3 UNION ALL SELECT 2,2,1 UNION ALL SELECT 2,3,4 UNION ALL SELECT 2,4,2
    UNION ALL SELECT 3,1,1 UNION ALL SELECT 3,2,2 UNION ALL SELECT 3,3,3 UNION ALL SELECT 3,4,4
    UNION ALL SELECT 3,5,9 UNION ALL SELECT 3,6,10 UNION ALL SELECT 3,7,11 UNION ALL SELECT 3,8,12
    UNION ALL SELECT 3,9,17 UNION ALL SELECT 3,10,19
    UNION ALL SELECT 4,1,4 UNION ALL SELECT 4,2,3 UNION ALL SELECT 4,3,2 UNION ALL SELECT 4,4,1
    UNION ALL SELECT 4,5,12 UNION ALL SELECT 4,6,11 UNION ALL SELECT 4,7,10 UNION ALL SELECT 4,8,9
    UNION ALL SELECT 4,9,19 UNION ALL SELECT 4,10,17
    UNION ALL SELECT 5,1,2 UNION ALL SELECT 5,2,4 UNION ALL SELECT 5,3,1 UNION ALL SELECT 5,4,3
    UNION ALL SELECT 5,5,10 UNION ALL SELECT 5,6,12 UNION ALL SELECT 5,7,9 UNION ALL SELECT 5,8,11
    UNION ALL SELECT 5,9,17 UNION ALL SELECT 5,10,19
    UNION ALL SELECT 6,1,21 UNION ALL SELECT 6,2,22 UNION ALL SELECT 6,3,23 UNION ALL SELECT 6,4,24
    UNION ALL SELECT 7,1,24 UNION ALL SELECT 7,2,23 UNION ALL SELECT 7,3,22 UNION ALL SELECT 7,4,21
) qn ON qn.vid = v.id
JOIN questions q ON q.id = qn.qid;

INSERT INTO exam_variant_answers
    (id, variant_question_id, answer_id, order_index, content_snapshot, image_url_snapshot, is_correct_snapshot)
SELECT 50000*vq.id + ROW_NUMBER() OVER (PARTITION BY vq.id ORDER BY a.id),
       vq.id, a.id,
       ROW_NUMBER() OVER (PARTITION BY vq.id ORDER BY a.id),
       a.content, a.image_url, a.is_correct
FROM exam_variant_questions vq
JOIN answers a ON a.question_id = vq.question_id;

-- ============================================================
-- 3. Phân công thí sinh (8 em cho mỗi kỳ thi)
-- ============================================================
INSERT INTO exam_participants (exam_id, user_id, deleted)
SELECT e.id, u.id, 0 FROM exams e CROSS JOIN users u
WHERE u.role = 'STUDENT' AND u.id BETWEEN 4 AND 11;

-- ============================================================
-- 4. Phiên thi & Kết quả đã chấm (8 thí sinh × 3 kỳ thi = 24 phiên)
--    Điểm được tính exact-set-match trên variant thực tế của từng phiên
--    để bảng điểm, lịch sử điểm và chi tiết bài làm khớp 100%.
-- ============================================================
DROP TEMPORARY TABLE IF EXISTS tmp_scores;
CREATE TEMPORARY TABLE tmp_scores (
    user_id INT, exam_id INT, variant_id INT,
    score FLOAT, total_correct INT, total_questions INT,
    submitted_at DATETIME
);

INSERT INTO tmp_scores (user_id, exam_id, variant_id, score, total_correct, total_questions, submitted_at)
SELECT s.user_id, s.exam_id, s.variant_id,
       ROUND(10.0 * SUM(s.is_correct) / COUNT(*), 2),
       SUM(s.is_correct), COUNT(*),
       s.submitted_at
FROM (
    SELECT u.id user_id, e.id exam_id,
           CASE WHEN u.id % 2 = 0 THEN
                (SELECT MIN(id) FROM exam_variants WHERE exam_id = e.id)
           ELSE
                (SELECT MAX(id) FROM exam_variants WHERE exam_id = e.id)
           END variant_id,
           DATE_ADD('2026-12-20 09:00:00',
                    INTERVAL (e.id * 120 + (u.id - 3) * 35) MINUTE) submitted_at,
           CASE WHEN
                (SELECT COUNT(*) FROM user_answer_selections uas
                 JOIN user_answers ua ON ua.id = uas.user_answer_id
                 WHERE ua.variant_question_id = vq.id
                   AND uas.selected_answer_id IN (
                       SELECT va2.answer_id FROM exam_variant_answers va2
                       WHERE va2.variant_question_id = vq.id AND va2.is_correct_snapshot = 1
                   )
                ) = (SELECT COUNT(*) FROM exam_variant_answers va3
                     WHERE va3.variant_question_id = vq.id AND va3.is_correct_snapshot = 1)
                AND (SELECT COUNT(*) FROM user_answers ua2
                     WHERE ua2.variant_question_id = vq.id) > 0
           THEN 1 ELSE 0 END is_correct
    FROM users u
    CROSS JOIN exams e
    JOIN exam_variant_questions vq ON vq.variant_id = (
        CASE WHEN u.id % 2 = 0 THEN
            (SELECT MIN(id) FROM exam_variants WHERE exam_id = e.id)
        ELSE
            (SELECT MAX(id) FROM exam_variants WHERE exam_id = e.id)
        END
    )
    WHERE u.role = 'STUDENT' AND u.id BETWEEN 4 AND 11
) s
GROUP BY s.user_id, s.exam_id, s.variant_id, s.submitted_at;

INSERT INTO exam_sessions
    (id, exam_id, user_id, variant_id, attempt_no, start_time, end_time, deadline_at,
     submit_source, last_saved_at, status, deleted)
SELECT 1000*t.exam_id + t.user_id, t.exam_id, t.user_id, t.variant_id, 1,
       DATE_SUB(t.submitted_at, INTERVAL e.duration MINUTE),
       t.submitted_at, t.submitted_at,
       'MANUAL', DATE_SUB(t.submitted_at, INTERVAL 1 MINUTE), 'SUBMITTED', 0
FROM tmp_scores t
JOIN exams e ON e.id = t.exam_id;

-- Đáp án thí sinh: chọn đúng ~85% số câu, câu còn lại chọn sai (có cả bỏ trống)
DROP TEMPORARY TABLE IF EXISTS tmp_ua;
CREATE TEMPORARY TABLE tmp_ua (
    id INT AUTO_INCREMENT PRIMARY KEY,
    exam_session_id INT,
    variant_question_id INT,
    user_id INT
);

INSERT INTO tmp_ua (exam_session_id, variant_question_id, user_id)
SELECT es.id, vq.id, es.user_id
FROM exam_sessions es
JOIN exam_variant_questions vq ON vq.variant_id = es.variant_id
WHERE (vq.order_index + es.user_id + es.exam_id) % 9 <> 0;

INSERT INTO user_answers (id, exam_session_id, variant_question_id)
SELECT id, exam_session_id, variant_question_id FROM tmp_ua;

INSERT INTO user_answer_selections (user_answer_id, selected_answer_id)
SELECT ua.id,
       CASE WHEN (vq.order_index + ua.user_id + es.exam_id) % 7 = 0 THEN wrong.answer_id
            ELSE right_ans.answer_id END
FROM tmp_ua ua
JOIN user_answers real_ua ON real_ua.id = ua.id
JOIN exam_sessions es ON es.id = ua.exam_session_id
JOIN exam_variant_questions vq ON vq.id = ua.variant_question_id
JOIN (
    SELECT va.variant_question_id, MIN(va.answer_id) answer_id
    FROM exam_variant_answers va WHERE va.is_correct_snapshot = 1
    GROUP BY va.variant_question_id
) right_ans ON right_ans.variant_question_id = vq.id
JOIN (
    SELECT va.variant_question_id, MIN(va.answer_id) answer_id
    FROM exam_variant_answers va WHERE va.is_correct_snapshot = 0
    GROUP BY va.variant_question_id
) wrong ON wrong.variant_question_id = vq.id;

-- Tính lại results từ dữ liệu đáp án thật (exact-set-match) để đồng bộ tuyệt đối
INSERT INTO results (id, exam_session_id, score, total_correct, submitted_at, deleted)
SELECT es.id, es.id,
       ROUND(10.0 * SUM(
           CASE WHEN
               (SELECT COUNT(*) FROM user_answer_selections uas
                WHERE uas.user_answer_id = ua.id
                  AND uas.selected_answer_id IN (
                      SELECT va.answer_id FROM exam_variant_answers va
                      WHERE va.variant_question_id = vq.id AND va.is_correct_snapshot = 1
                  )
               ) = (SELECT COUNT(*) FROM exam_variant_answers va2
                    WHERE va2.variant_question_id = vq.id AND va2.is_correct_snapshot = 1)
               AND (SELECT COUNT(*) FROM user_answer_selections uas2 WHERE uas2.user_answer_id = ua.id)
                   = (SELECT COUNT(*) FROM exam_variant_answers va3
                      WHERE va3.variant_question_id = vq.id AND va3.is_correct_snapshot = 1)
           THEN 1 ELSE 0 END
       ) / (SELECT COUNT(*) FROM exam_variant_questions vq2 WHERE vq2.variant_id = es.variant_id), 2),
       SUM(
           CASE WHEN
               (SELECT COUNT(*) FROM user_answer_selections uas
                WHERE uas.user_answer_id = ua.id
                  AND uas.selected_answer_id IN (
                      SELECT va.answer_id FROM exam_variant_answers va
                      WHERE va.variant_question_id = vq.id AND va.is_correct_snapshot = 1
                  )
               ) = (SELECT COUNT(*) FROM exam_variant_answers va2
                    WHERE va2.variant_question_id = vq.id AND va2.is_correct_snapshot = 1)
               AND (SELECT COUNT(*) FROM user_answer_selections uas2 WHERE uas2.user_answer_id = ua.id)
                   = (SELECT COUNT(*) FROM exam_variant_answers va3
                      WHERE va3.variant_question_id = vq.id AND va3.is_correct_snapshot = 1)
           THEN 1 ELSE 0 END
       ),
       es.end_time, 0
FROM exam_sessions es
JOIN user_answers ua ON ua.exam_session_id = es.id
JOIN exam_variant_questions vq ON vq.id = ua.variant_question_id
GROUP BY es.id;

-- ============================================================
-- 5. Đề thi giấy (2 đề, snapshot đầy đủ, layout OMR 4 lựa chọn)
--    Đề 1: 20 câu Toán (Chương 1: 8 + Chương 2: 8 + Chương 3: 4),ACTIVE
--    Đề 2: 10 câu Vật lý (Chương 1: 4 + Chương 2: 4 + ... ), ACTIVE
-- ============================================================
INSERT INTO paper_exams
    (id, title, subject_id, duration_minutes, total_questions, status, show_answers,
     omr_layout, created_by, created_at, updated_at, deleted)
VALUES
 (1, 'Đề giấy số 01 - Kiểm tra Hàm số & Lượng giác', 1, 45, 20, 'ACTIVE', 1,
     '{"bubble_radius":16,"choice_spacing":64,"row_spacing":56,"margin_top":330,"margin_left":150,"page_width":850,"page_height":1100,"marker_size":80,"marker_margin":30,"columns":2,"rows_per_column":10,"column_spacing":324,"questions_per_page":20,"choices_per_q":4}',
     2, '2026-12-18 08:00:00', '2026-12-18 08:00:00', 0),
 (2, 'Đề giấy số 02 - Kiểm tra Điện học & Từ trường', 2, 30, 8, 'ACTIVE', 1,
     '{"bubble_radius":16,"choice_spacing":64,"row_spacing":56,"margin_top":330,"margin_left":150,"page_width":850,"page_height":1100,"marker_size":80,"marker_margin":30,"columns":2,"rows_per_column":4,"column_spacing":324,"questions_per_page":8,"choices_per_q":4}',
     3, '2026-12-19 08:00:00', '2026-12-19 08:00:00', 0);

INSERT INTO paper_exam_chapter_configs (paper_exam_id, chapter_id, question_count, deleted) VALUES
 (1, 1, 8, 0), (1, 2, 8, 0), (1, 3, 4, 0),
 (2, 4, 4, 0), (2, 5, 4, 0);

INSERT INTO paper_exam_questions
    (id, paper_exam_id, question_id, chapter_id, order_index,
     content_snapshot, image_url_snapshot, deleted)
SELECT 100*pe.id + qn.ord, pe.id, q.id, q.chapter_id, qn.ord,
       q.content, q.image_url, 0
FROM paper_exams pe
JOIN (
    SELECT 1 peid, 1 ord, 1 qid
    UNION ALL SELECT 1,2,3 UNION ALL SELECT 1,3,2 UNION ALL SELECT 1,4,4
    UNION ALL SELECT 1,5,5 UNION ALL SELECT 1,6,7 UNION ALL SELECT 1,7,6 UNION ALL SELECT 1,8,8
    UNION ALL SELECT 1,9,9 UNION ALL SELECT 1,10,11 UNION ALL SELECT 1,11,10 UNION ALL SELECT 1,12,12
    UNION ALL SELECT 1,13,14 UNION ALL SELECT 1,14,13 UNION ALL SELECT 1,15,16 UNION ALL SELECT 1,16,15
    UNION ALL SELECT 1,17,17 UNION ALL SELECT 1,18,18 UNION ALL SELECT 1,19,19 UNION ALL SELECT 1,20,20
    UNION ALL SELECT 2,1,21 UNION ALL SELECT 2,2,22 UNION ALL SELECT 2,3,23 UNION ALL SELECT 2,4,24
    UNION ALL SELECT 2,5,25 UNION ALL SELECT 2,6,26 UNION ALL SELECT 2,7,27 UNION ALL SELECT 2,8,28
) qn ON qn.peid = pe.id
JOIN questions q ON q.id = qn.qid;

INSERT INTO paper_exam_answers
    (paper_exam_question_id, answer_id, order_index,
     content_snapshot, image_url_snapshot, is_correct_snapshot, deleted)
SELECT peq.id, a.id,
       ROW_NUMBER() OVER (PARTITION BY peq.id ORDER BY a.id),
       a.content, a.image_url, a.is_correct, 0
FROM paper_exam_questions peq
JOIN answers a ON a.question_id = peq.question_id;
