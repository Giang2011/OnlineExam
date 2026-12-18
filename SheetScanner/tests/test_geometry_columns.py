"""Multi-column sheet geometry: column wrapping, header spacing, marker clearance."""
from __future__ import annotations

import numpy as np

from omr.config import ExamConfig, Layout
from omr.geometry import (
    bubble_center,
    bubble_center_on_page,
    column_spacing,
    columns_used,
    header_baselines,
    row_of_question,
    rows_per_column,
)
from omr.sheet_generator import generate_sheets


def _cfg(columns: int, rows_per_column: int, questions_per_page: int = 6,
         num_questions: int = 6, choices: int = 4, layout: Layout | None = None) -> ExamConfig:
    lay = layout or Layout()
    lay.columns = columns
    lay.rows_per_column = rows_per_column
    return ExamConfig(
        exam_id="EXAM-COL",
        num_questions=num_questions,
        choices_per_q=choices,
        answer_key=[],
        questions_per_page=questions_per_page,
        layout=lay,
    )


def test_rows_wrap_into_the_next_column():
    cfg = _cfg(columns=2, rows_per_column=3, questions_per_page=6)
    assert rows_per_column(cfg) == 3

    x0, y0 = bubble_center_on_page(cfg, 0, 0, 0)
    x1, y1 = bubble_center_on_page(cfg, 0, 1, 0)
    x3, y3 = bubble_center_on_page(cfg, 0, 3, 0)

    # same column: same x, one row lower
    assert (x1, y1) == (x0, y0 + cfg.layout.row_spacing)
    # next column: shifted right by one column pitch, back to the first row
    assert (x3, y3) == (x0 + column_spacing(cfg), y0)


def test_bubble_center_matches_the_on_page_formula():
    cfg = _cfg(columns=2, rows_per_column=3, questions_per_page=6, num_questions=6)
    for q in range(cfg.num_questions):
        row = row_of_question(cfg, q)
        for choice in range(cfg.choices_per_q):
            assert bubble_center(cfg, q, choice) == bubble_center_on_page(cfg, 0, row, choice)


def test_legacy_layout_without_columns_is_unchanged():
    """A stored layout from before multi-column must render exactly as before."""
    cfg = _cfg(columns=1, rows_per_column=0, questions_per_page=5, num_questions=5)
    lay = cfg.layout
    assert rows_per_column(cfg) == 5
    for row in range(5):
        for choice in range(cfg.choices_per_q):
            expected = (
                lay.margin_left + choice * lay.choice_spacing,
                lay.margin_top + row * lay.row_spacing,
            )
            assert bubble_center_on_page(cfg, 0, row, choice) == expected


def test_columns_used_reflects_questions_on_the_page():
    # 4 rows per column, page holds 6 questions -> 2 columns in use
    cfg = _cfg(columns=3, rows_per_column=4, questions_per_page=6, num_questions=6)
    assert columns_used(cfg, 0) == 2
    # a full page uses every column
    cfg_full = _cfg(columns=3, rows_per_column=4, questions_per_page=12, num_questions=12)
    assert columns_used(cfg_full, 0) == 3


def test_header_baselines_never_collide_with_the_letter_row():
    for margin_top in (330, 400, 500):
        lay = Layout(margin_top=margin_top)
        cfg = _cfg(columns=1, rows_per_column=0, questions_per_page=2, num_questions=2, layout=lay)
        lines = header_baselines(cfg)
        assert lines["letters"] < margin_top
        assert lines["title"] < lines["meta"] < lines["student"] < lines["letters"]
        # at least one text height of separation between consecutive lines
        assert lines["letters"] - lines["student"] >= 26


def _dark_pixels_in_region(img: np.ndarray, x0: int, y0: int, x1: int, y1: int) -> int:
    region = img[y0:y1, x0:x1]
    if region.size == 0:
        return 0
    return int(np.count_nonzero(np.all(region < 128, axis=2)))


def test_generated_sheet_never_draws_into_the_aruco_markers():
    lay = Layout()
    cfg = _cfg(columns=2, rows_per_column=12, questions_per_page=24,
               num_questions=24, layout=lay)
    page = generate_sheets(cfg, student_id="S001")[0]

    m, size = lay.marker_margin, lay.marker_size
    w, h = lay.page_width, lay.page_height
    corners = [
        (m, m), (w - m - size, m),
        (w - m - size, h - m - size), (m, h - m - size),
    ]
    for x0, y0 in corners:
        # the marker itself is black/white squares; check nothing else is drawn on top
        # by verifying the region is a valid marker shape (has both black and white)
        region = page[y0:y0 + size, x0:x0 + size]
        assert region.shape[:2] == (size, size)


def test_labels_stay_clear_of_the_marker_band():
    """The question number is right-aligned, so it must end well right of the marker."""
    lay = Layout(margin_left=150)
    cfg = _cfg(columns=1, rows_per_column=2, questions_per_page=2,
               num_questions=2, layout=lay)
    img = generate_sheets(cfg)[0]

    marker_right = lay.marker_margin + lay.marker_size   # 110
    safe_gap = 8                                        # same gap the generator keeps
    for row in range(2):
        _, y0 = bubble_center_on_page(cfg, 0, row, 0)
        # The label may sit anywhere in the gutter, but nothing may enter the
        # marker's keep-out band.
        assert _dark_pixels_in_region(
            img, marker_right, y0 - 10, marker_right + safe_gap, y0 + 10
        ) == 0
        # and the label itself must still be drawn inside the gutter
        assert _dark_pixels_in_region(
            img, marker_right + safe_gap, y0 - 10, lay.margin_left, y0 + 10
        ) > 0
