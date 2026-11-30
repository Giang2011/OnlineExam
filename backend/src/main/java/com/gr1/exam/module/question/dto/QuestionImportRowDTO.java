package com.gr1.exam.module.question.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Câu hỏi đã parse từ Excel, dùng nội bộ giữa các bước import. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestionImportRowDTO {

    private int row;
    private String code;
    private String subjectName;
    private String chapterName;
    private String content;
    private byte[] imageBytes;
    private String imageExtension;
    private List<AnswerImportRowDTO> answers;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnswerImportRowDTO {
        private int row;
        private String content;
        private boolean correct;
        private byte[] imageBytes;
        private String imageExtension;
    }
}
