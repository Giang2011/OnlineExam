package com.gr1.exam.module.paperexam.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class PaperExamResponseDTO {
    private Integer id;
    private String title;
    private Integer subjectId;
    private String subjectName;
    private Integer durationMinutes;
    private Integer totalQuestions;

    /**
     * Số câu trên mỗi trang phiếu OMR của đề này.
     * Client cần biết để biết mỗi trang chứa bao nhiêu câu khi ghép nhiều ảnh.
     */
    private Integer omrQuestionsPerPage;

    /** Số lựa chọn tối đa mỗi câu của đề (A..E). */
    private Integer omrChoicesPerQ;

    /** Số cột câu hỏi trên một trang phiếu OMR. */
    private Integer omrColumns;

    /** Số hàng câu hỏi trong mỗi cột. */
    private Integer omrRowsPerColumn;

    /**
     * Layout OMR gốc (JSON) đã lưu với đề.
     *
     * <p>Client cần đủ toạ độ để dựng lại đúng phiếu (ví dụ script e2e tô ô đúng
     * vị trí) thay vì lặp lại công thức tính layout.
     */
    private String omrLayout;

    /** Số trang phiếu OMR cần thiết cho đề này. */
    private Integer omrPageCount;

    private Boolean showAnswers;
    private String status;
    private Integer createdById;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<PaperExamChapterConfigResponseDTO> chapterConfigs;
}
