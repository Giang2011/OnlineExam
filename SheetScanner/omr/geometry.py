"""Shared sheet geometry.

The generator draws bubbles and markers at these coordinates, the detector warps
a photographed sheet back to this exact canonical page, and the grader reads bubbles
from these same coordinates. Keeping the math in one place guarantees they agree.

The page coordinate system is simply the generated page: (0, 0) top-left, size
(layout.page_width, layout.page_height).

Multi-page support
------------------
A sheet may be longer than one canonical page. Every question has a *global*
index (0-based, across the whole exam); it lives on page ``q // questions_per_page``
at row ``q % questions_per_page``. Bubbles are always laid out relative to the
top of their own page, so each page has the same geometry.

Multi-column support
--------------------
Rows are laid out top-to-bottom inside a column and then wrapped into the next
column. ``layout.columns`` / ``layout.rows_per_column`` / ``layout.column_spacing``
come from the backend (Java owns the capacity decision); when they are absent the
layout falls back to a single column, which is byte-for-byte the old behaviour.
"""
from __future__ import annotations

import math
from typing import Dict, List, Tuple

import numpy as np

from .config import ExamConfig

# ArUco marker IDs by corner, in clockwise order from top-left.
MARKER_IDS = {"tl": 0, "tr": 1, "br": 2, "bl": 3}
# Order used everywhere a 4-point quad is needed: TL, TR, BR, BL.
CORNER_ORDER = ("tl", "tr", "br", "bl")

# Horizontal room reserved left of every column for the question number.
LABEL_GUTTER = 60
# Breathing room between the last bubble of a column and the label of the next.
COLUMN_GAP = 20
# Widest question number we expect ("1000.") so the label never runs into a marker.
LABEL_MAX_WIDTH = 40
# Smallest gap between a marker and any drawn text.
MARKER_TEXT_GAP = 8
# Vertical gap between a bubble's bottom edge and the next marker band.
BOTTOM_SAFE_GAP = 8


def page_count(cfg: ExamConfig) -> int:
    """Number of canonical pages needed to hold every question of the exam."""
    return cfg.page_count


def page_of_question(cfg: ExamConfig, q: int) -> int:
    """0-based page index holding global question `q`."""
    return q // cfg.questions_per_page


def row_of_question(cfg: ExamConfig, q: int) -> int:
    """0-based row index of global question `q` within its page."""
    return q % cfg.questions_per_page


# --- multi-column helpers ---------------------------------------------------

def columns(cfg: ExamConfig) -> int:
    """Number of question columns per page (at least one)."""
    return max(1, cfg.layout.columns)


def rows_per_column(cfg: ExamConfig) -> int:
    """Rows per column; explicit layout wins, otherwise spread rows evenly."""
    if cfg.layout.rows_per_column > 0:
        return cfg.layout.rows_per_column
    return max(1, math.ceil(cfg.questions_per_page / columns(cfg)))


def column_spacing(cfg: ExamConfig) -> int:
    """Horizontal distance between two column origins."""
    if cfg.layout.column_spacing > 0:
        return cfg.layout.column_spacing
    lay = cfg.layout
    bubble_span = (cfg.choices_per_q - 1) * lay.choice_spacing + 2 * lay.bubble_radius
    return LABEL_GUTTER + bubble_span + COLUMN_GAP


def column_of_row(cfg: ExamConfig, row: int) -> int:
    """0-based column holding row `row`."""
    return row // rows_per_column(cfg)


def row_in_column(cfg: ExamConfig, row: int) -> int:
    """0-based row index of row `row` inside its column."""
    return row % rows_per_column(cfg)


def bubble_center_on_page(cfg: ExamConfig, page_index: int, row: int, choice: int) -> Tuple[int, int]:
    """Center (x, y) of a bubble by explicit page index and row within that page."""
    lay = cfg.layout
    x = lay.margin_left + column_of_row(cfg, row) * column_spacing(cfg) + choice * lay.choice_spacing
    y = lay.margin_top + row_in_column(cfg, row) * lay.row_spacing
    return x, y


def bubble_center(cfg: ExamConfig, q: int, choice: int) -> Tuple[int, int]:
    """Center (x, y) in canonical page pixels of the bubble for question `q`, choice `choice`.

    `q` is the *global* 0-based question index; the function resolves which page and
    row it belongs to.
    """
    return bubble_center_on_page(cfg, page_of_question(cfg, q), row_of_question(cfg, q), choice)


def marker_centers(cfg: ExamConfig) -> dict:
    """Center (x, y) of each corner ArUco marker, keyed 'tl'/'tr'/'br'/'bl'."""
    lay = cfg.layout
    half = lay.marker_size / 2.0
    near = lay.marker_margin + half
    right = lay.page_width - lay.marker_margin - half
    bottom = lay.page_height - lay.marker_margin - half
    return {
        "tl": (near, near),
        "tr": (right, near),
        "br": (right, bottom),
        "bl": (near, bottom),
    }


def marker_reference_quad(cfg: ExamConfig) -> np.ndarray:
    """Marker centers as a (4, 2) float32 array in TL, TR, BR, BL order."""
    centers = marker_centers(cfg)
    return np.array([centers[c] for c in CORNER_ORDER], dtype="float32")


def all_bubble_centers(cfg: ExamConfig) -> List[List[Tuple[int, int]]]:
    """Nested list: per question, the (x, y) center of every choice bubble."""
    return [
        [bubble_center(cfg, q, c) for c in range(cfg.choices_per_q)]
        for q in range(cfg.num_questions)
    ]


def header_baselines(cfg: ExamConfig) -> Dict[str, int]:
    """Baselines of the header text, derived from `margin_top` instead of hardcoded.

    Computed bottom-up from the first bubble row so the header can never collide
    with the choice-letter row, whatever `margin_top` the layout uses.
    """
    lay = cfg.layout
    # Each gap is sized from the glyph height of the line above (scale 0.6 ->
    # ~17px + descender), plus a few pixels of air.
    letters = lay.margin_top - lay.row_spacing + 6
    student = letters - 30
    meta = student - 27
    title = meta - 33
    return {"title": title, "meta": meta, "student": student, "letters": letters}


def columns_used(cfg: ExamConfig, page_index: int) -> int:
    """How many columns the questions of `page_index` actually occupy."""
    on_page = len(cfg.questions_on_page(page_index))
    if on_page == 0:
        return 1
    return min(columns(cfg), math.ceil(on_page / rows_per_column(cfg)))
