package com.gr1.exam.module.question.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Kết quả sau khi import câu hỏi từ Excel. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestionImportResultDTO {

    private int createdQuestionCount;
    private int createdSubjectCount;
    private int createdChapterCount;
    private List<QuestionImportErrorDTO> errors;
}
