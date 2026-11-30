package com.gr1.exam.module.question.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Lỗi của một dòng trong file Excel import. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestionImportErrorDTO {

    private String sheet;
    private int row;

    /** Tên cột (Mã, Môn học, Chương, Nội dung, Đáp án...). */
    private String field;

    private String message;
}
