package com.gr1.exam.module.paperexam.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gr1.exam.module.paperexam.service.OmrLayoutGeometry.Grid;
import com.gr1.exam.module.paperexam.service.OmrLayoutGeometry.LayoutValues;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OmrLayoutGeometryTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final LayoutValues LAYOUT = LayoutValues.DEFAULTS;

    @Test
    void four_choices_use_two_columns_of_twelve_rows() {
        Grid grid = OmrLayoutGeometry.resolve(LAYOUT, 4, 40);
        assertThat(grid.columns()).isEqualTo(2);
        assertThat(grid.rowsPerColumn()).isEqualTo(12);
        assertThat(grid.questionsPerPage()).isEqualTo(24);
        assertThat(grid.capacity()).isEqualTo(24);
    }

    @Test
    void five_choices_still_fit_two_columns() {
        Grid grid = OmrLayoutGeometry.resolve(LAYOUT, 5, 40);
        assertThat(grid.columns()).isEqualTo(2);
        assertThat(grid.questionsPerPage()).isEqualTo(24);
    }

    @Test
    void three_choices_fit_three_columns() {
        Grid grid = OmrLayoutGeometry.resolve(LAYOUT, 3, 40);
        assertThat(grid.columns()).isEqualTo(3);
        assertThat(grid.questionsPerPage()).isEqualTo(36);
    }

    @Test
    void two_choices_fit_four_columns() {
        Grid grid = OmrLayoutGeometry.resolve(LAYOUT, 2, 60);
        assertThat(grid.columns()).isEqualTo(4);
        assertThat(grid.questionsPerPage()).isEqualTo(48);
    }

    @Test
    void a_short_exam_keeps_all_questions_on_one_page() {
        Grid grid = OmrLayoutGeometry.resolve(LAYOUT, 4, 7);
        assertThat(grid.questionsPerPage()).isEqualTo(7);
        // 7 questions over 2 columns -> 4 rows per column
        assertThat(grid.rowsPerColumn()).isEqualTo(4);
    }

    @Test
    void margin_left_is_pushed_out_to_clear_the_marker_and_the_label() {
        LayoutValues configured = new LayoutValues(16, 64, 56, 330, 150, 850, 1100, 80, 30);
        // 30 + 80 + 8 + 40 + 12
        assertThat(configured.safeMarginLeft()).isEqualTo(170);
        // a layout that already leaves more room is respected
        LayoutValues wide = new LayoutValues(16, 64, 56, 330, 220, 850, 1100, 80, 30);
        assertThat(wide.safeMarginLeft()).isEqualTo(220);
    }

    @Test
    void bubbles_never_leave_the_usable_area() {
        for (int choices = 2; choices <= 5; choices++) {
            Grid grid = OmrLayoutGeometry.resolve(LAYOUT, choices, 200);
            int lastColumnX = grid.marginLeft() + (grid.columns() - 1) * grid.columnSpacing();
            int lastBubbleRight = lastColumnX + (choices - 1) * LAYOUT.choiceSpacing() + LAYOUT.bubbleRadius();
            assertThat(lastBubbleRight)
                    .as("choices=%d", choices)
                    .isLessThanOrEqualTo(LAYOUT.usableRight());

            int lastRowY = LAYOUT.marginTop() + (grid.rowsPerColumn() - 1) * LAYOUT.rowSpacing()
                    + LAYOUT.bubbleRadius();
            assertThat(lastRowY).isLessThanOrEqualTo(LAYOUT.usableBottom());
        }
    }

    @Test
    void layout_json_carries_the_grid_and_the_original_dimensions() throws Exception {
        Grid grid = OmrLayoutGeometry.resolve(LAYOUT, 4, 40);
        String json = OmrLayoutGeometry.toLayoutJson(LAYOUT, 4, grid, MAPPER);
        var node = MAPPER.readTree(json);

        assertThat(node.get("columns").asInt()).isEqualTo(2);
        assertThat(node.get("rows_per_column").asInt()).isEqualTo(12);
        assertThat(node.get("questions_per_page").asInt()).isEqualTo(24);
        assertThat(node.get("choices_per_q").asInt()).isEqualTo(4);
        assertThat(node.get("margin_left").asInt()).isEqualTo(170);
        assertThat(node.get("page_width").asInt()).isEqualTo(850);
        assertThat(node.get("marker_size").asInt()).isEqualTo(80);
    }

    @Test
    void layout_values_fall_back_to_defaults_when_json_is_missing_or_broken() {
        assertThat(LayoutValues.fromJson(null, MAPPER)).isEqualTo(LayoutValues.DEFAULTS);
        assertThat(LayoutValues.fromJson("{not json", MAPPER)).isEqualTo(LayoutValues.DEFAULTS);

        LayoutValues parsed = LayoutValues.fromJson(
                "{\"row_spacing\":40,\"page_height\":1200}", MAPPER);
        assertThat(parsed.rowSpacing()).isEqualTo(40);
        assertThat(parsed.pageHeight()).isEqualTo(1200);
        assertThat(parsed.choiceSpacing()).isEqualTo(LayoutValues.DEFAULTS.choiceSpacing());
    }
}
