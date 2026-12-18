"""The service rejects a questionsPerPage that would overflow an explicit grid."""
from __future__ import annotations

import pytest

from service.app import _build_config


def test_rejects_questions_per_page_beyond_the_grid_capacity():
    with pytest.raises(ValueError, match="exceeds the layout capacity"):
        _build_config(
            num_questions=40,
            choices_per_q=4,
            questions_per_page=30,
            layout={"columns": 2, "rows_per_column": 12},
        )


def test_accepts_questions_per_page_within_the_grid_capacity():
    cfg = _build_config(
        num_questions=24,
        choices_per_q=4,
        questions_per_page=24,
        layout={"columns": 2, "rows_per_column": 12},
    )
    assert cfg.questions_per_page == 24
    assert cfg.layout.columns == 2


def test_legacy_layout_without_a_grid_is_not_validated():
    # rows_per_column == 0 means "derive", so no capacity check applies
    cfg = _build_config(
        num_questions=40,
        choices_per_q=4,
        questions_per_page=40,
        layout={"margin_left": 150},
    )
    assert cfg.questions_per_page == 40
