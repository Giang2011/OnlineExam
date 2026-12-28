"""Cài đặt dữ liệu mẫu sạch cho báo cáo/demo.

Chạy từ thư mục `backend`:
    python src/main/resources/demo-assets/demo_seed.py

Script sẽ:
1. Copy ảnh minh họa vào `backend/uploads/questions` và `backend/uploads/answers`.
2. Nạp lại toàn bộ `online_exam_db` từ `sql_init/demo_seed.sql` + `demo_seed_exams.sql`.

Tất cả tài khoản demo dùng mật khẩu: 12345678
"""
from pathlib import Path
import shutil
import subprocess
import sys

BACKEND = Path(__file__).resolve().parents[4]
ASSETS = BACKEND / "src" / "main" / "resources" / "demo-assets" / "images"
UPLOADS = BACKEND / "uploads"
MYSQL = Path("C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe")

QUESTION_IMAGES = [
    "parabola-question.png",
    "tangent-derivative.png",
    "unit-circle.png",
    "ha-long-question.jpg",
]
ANSWER_IMAGES = [
    "parabola-roots.png",
    "tangent-slope.png",
    "unit-circle-45.png",
]


def copy_images():
    (UPLOADS / "questions").mkdir(parents=True, exist_ok=True)
    (UPLOADS / "answers").mkdir(parents=True, exist_ok=True)
    for name in QUESTION_IMAGES:
        shutil.copy2(ASSETS / name, UPLOADS / "questions" / name)
    for name in ANSWER_IMAGES:
        shutil.copy2(ASSETS / name, UPLOADS / "answers" / name)
    print(f"Đã copy {len(QUESTION_IMAGES)} ảnh câu hỏi, {len(ANSWER_IMAGES)} ảnh đáp án.")


def load_sql():
    sql = ""
    for name in ("demo_seed.sql", "demo_seed_exams.sql"):
        sql += (BACKEND / "sql_init" / name).read_text(encoding="utf-8") + "\n"
    cmd = [
        str(MYSQL), "-u", "root", "--default-character-set=utf8mb4", "online_exam_db"
    ]
    result = subprocess.run(cmd, input=sql.encode("utf-8"), capture_output=True)
    # Chạy hai phiên mysql: phiên 1 TRUNCATE (cần FOREIGN_KEY_CHECKS=0 trong cùng
    # kết nối), phiên 2 nạp dữ liệu — tránh vượt giới hạn packet khi gộp quá lớn.
    setup_sql = ""
    data_sql = ""
    in_setup = True
    for stmt in sql.split(";"):
        stmt = stmt.strip()
        if not stmt:
            continue
        if stmt.startswith("SET FOREIGN_KEY_CHECKS = 1"):
            in_setup = False
            continue
        if in_setup:
            setup_sql += stmt + ";\n"
        else:
            data_sql += stmt + ";\n"

    for chunk, label in ((setup_sql, "dọn dữ liệu cũ"), (data_sql, "nạp dữ liệu mẫu")):
        result = subprocess.run(cmd, input=chunk.encode("utf-8"), capture_output=True)
        if result.returncode != 0:
            print(f"Lỗi khi {label}:", file=sys.stderr)
            print(result.stderr.decode("utf-8", errors="replace"), file=sys.stderr)
            raise SystemExit(result.returncode)
    print("Đã nạp sạch dữ liệu mẫu vào online_exam_db.")


def main():
    copy_images()
    load_sql()
    print("Xong. Đăng nhập: admin / 12345678 (hoặc gv.nguyen, hs.20250001 ... cùng mật khẩu).")


if __name__ == "__main__":
    main()
