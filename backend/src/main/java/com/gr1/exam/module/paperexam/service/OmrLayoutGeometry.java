package com.gr1.exam.module.paperexam.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Hình học của một trang phiếu OMR: chọn được bao nhiêu cột, bao nhiêu hàng,
 * và do đó tối đa bao nhiêu câu trên một trang.
 *
 * <p>Lớp này cố tình không phụ thuộc Spring để test được thuần. Nó phải khớp
 * với các hằng số trong {@code SheetScanner/omr/geometry.py} (LABEL_GUTTER,
 * COLUMN_GAP...) vì Python vẽ phiếu theo cùng toạ độ.
 *
 * <p>Vì sao ở đây: layout từng bị cố định 14 câu/trang bất kể đề có 3 hay 5
 * lựa chọn, làm phí gần nửa bề ngang trang khi đề ít lựa chọn.
 */
public final class OmrLayoutGeometry {

    /** Chỗ dành bên trái mỗi cột cho số câu ("12."). */
    public static final int LABEL_GUTTER = 60;
    /** Khoảng cách giữa ô cuối của một cột và số câu của cột kế. */
    public static final int COLUMN_GAP = 20;
    /** Bề rộng lớn nhất của số câu ("1000."), để nhãn không chạm marker. */
    public static final int LABEL_MAX_WIDTH = 40;
    /** Khoảng hở tối thiểu giữa marker và chữ. */
    public static final int MARKER_TEXT_GAP = 8;
    /** Khoảng hở tối thiểu giữa đáy ô tô cuối cùng và vùng marker dưới. */
    public static final int BOTTOM_SAFE_GAP = 8;
    /** Khoảng cách từ mép phải nhãn số câu tới ô đầu tiên của cột. */
    public static final int LABEL_TO_BUBBLE = 12;

    private OmrLayoutGeometry() {
    }

    /** Các kích thước trang đến từ layout JSON; mặc định khớp {@code Layout} của Python. */
    public record LayoutValues(
            int bubbleRadius, int choiceSpacing, int rowSpacing, int marginTop, int marginLeft,
            int pageWidth, int pageHeight, int markerSize, int markerMargin) {

        public static final LayoutValues DEFAULTS = new LayoutValues(
                16, 64, 56, 330, 150, 850, 1100, 80, 30);

        /** Đọc từ JSON snake_case, thiếu field nào thì dùng mặc định field đó. */
        public static LayoutValues fromJson(String json, ObjectMapper mapper) {
            if (json == null || json.isBlank()) {
                return DEFAULTS;
            }
            try {
                return fromJson(mapper.readTree(json));
            } catch (Exception ex) {
                return DEFAULTS;
            }
        }

        public static LayoutValues fromJson(JsonNode node) {
            if (node == null || !node.isObject()) {
                return DEFAULTS;
            }
            return new LayoutValues(
                    intOr(node, "bubble_radius", DEFAULTS.bubbleRadius()),
                    intOr(node, "choice_spacing", DEFAULTS.choiceSpacing()),
                    intOr(node, "row_spacing", DEFAULTS.rowSpacing()),
                    intOr(node, "margin_top", DEFAULTS.marginTop()),
                    intOr(node, "margin_left", DEFAULTS.marginLeft()),
                    intOr(node, "page_width", DEFAULTS.pageWidth()),
                    intOr(node, "page_height", DEFAULTS.pageHeight()),
                    intOr(node, "marker_size", DEFAULTS.markerSize()),
                    intOr(node, "marker_margin", DEFAULTS.markerMargin()));
        }

        private static int intOr(JsonNode node, String field, int fallback) {
            JsonNode value = node.get(field);
            return value == null || value.isNull() ? fallback : value.asInt(fallback);
        }

        /** Cạnh trái vùng dùng được: luôn chừa chỗ cho marker và số câu. */
        public int safeMarginLeft() {
            return Math.max(marginLeft,
                    markerMargin + markerSize + MARKER_TEXT_GAP + LABEL_MAX_WIDTH + LABEL_TO_BUBBLE);
        }

        /** Đáy vùng dùng được: không bao giờ vẽ vào dải marker dưới. */
        public int usableBottom() {
            return pageHeight - markerMargin - markerSize;
        }

        /** Mép phải vùng dùng được. */
        public int usableRight() {
            return pageWidth - markerMargin;
        }
    }

    /** Kết quả chia lưới của một trang. */
    public record Grid(int columns, int rowsPerColumn, int columnSpacing,
                       int questionsPerPage, int marginLeft) {

        public int capacity() {
            return columns * rowsPerColumn;
        }
    }

    /** Khoảng cách ngang giữa hai cột (từ ô đầu cột này tới ô đầu cột kế). */
    public static int columnPitch(LayoutValues layout, int choicesPerQ) {
        int bubbleSpan = (choicesPerQ - 1) * layout.choiceSpacing() + 2 * layout.bubbleRadius();
        return LABEL_GUTTER + bubbleSpan + COLUMN_GAP;
    }

    /** Số cột tối đa vừa bề ngang trang với số lựa chọn đã cho. */
    public static int maxColumns(LayoutValues layout, int choicesPerQ) {
        int marginLeft = layout.safeMarginLeft();
        int pitch = columnPitch(layout, choicesPerQ);
        int lastBubbleOffset = (choicesPerQ - 1) * layout.choiceSpacing() + layout.bubbleRadius();
        int columns = 1;
        while (marginLeft + columns * pitch + lastBubbleOffset <= layout.usableRight()) {
            columns++;
        }
        return columns;
    }

    /** Số hàng tối đa mỗi cột, không chạm marker dưới. */
    public static int maxRowsPerColumn(LayoutValues layout) {
        int space = layout.usableBottom() - layout.bubbleRadius() - BOTTOM_SAFE_GAP - layout.marginTop();
        if (space < 0) {
            return 1;
        }
        return space / layout.rowSpacing() + 1;
    }

    /** Sức chứa một trang (số câu tối đa) với số lựa chọn đã cho. */
    public static int capacity(LayoutValues layout, int choicesPerQ) {
        return Math.max(1, maxColumns(layout, choicesPerQ) * maxRowsPerColumn(layout));
    }

    /**
     * Chia lưới cho một đề: số cột theo số lựa chọn, số hàng chia đều cột,
     * số câu mỗi trang là {@code min(totalQuestions, capacity)}.
     */
    public static Grid resolve(LayoutValues layout, int choicesPerQ, int totalQuestions) {
        int choices = Math.max(2, choicesPerQ);
        int columns = maxColumns(layout, choices);
        int maxRows = maxRowsPerColumn(layout);
        int capacity = Math.max(1, columns * maxRows);
        int questionsPerPage = totalQuestions > 0
                ? Math.max(1, Math.min(totalQuestions, capacity))
                : capacity;
        int rowsPerColumn = Math.max(1, (int) Math.ceil((double) questionsPerPage / columns));
        return new Grid(columns, rowsPerColumn, columnPitch(layout, choices),
                questionsPerPage, layout.safeMarginLeft());
    }

    /**
     * Layout JSON gửi xuống Python: mọi field của layout gốc cộng với lưới đã chọn.
     * Ghi bằng ObjectMapper thay vì nối chuỗi để không thể sinh JSON hỏng.
     */
    public static String toLayoutJson(LayoutValues layout, int choicesPerQ, Grid grid,
                                      ObjectMapper mapper) {
        ObjectNode node = mapper.createObjectNode();
        node.put("bubble_radius", layout.bubbleRadius());
        node.put("choice_spacing", layout.choiceSpacing());
        node.put("row_spacing", layout.rowSpacing());
        node.put("margin_top", layout.marginTop());
        node.put("margin_left", grid.marginLeft());
        node.put("page_width", layout.pageWidth());
        node.put("page_height", layout.pageHeight());
        node.put("marker_size", layout.markerSize());
        node.put("marker_margin", layout.markerMargin());
        node.put("columns", grid.columns());
        node.put("rows_per_column", grid.rowsPerColumn());
        node.put("column_spacing", grid.columnSpacing());
        node.put("questions_per_page", grid.questionsPerPage());
        node.put("choices_per_q", choicesPerQ);
        return node.toString();
    }
}
