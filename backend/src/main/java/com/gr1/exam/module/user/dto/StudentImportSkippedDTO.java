package com.gr1.exam.module.user.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Một dòng không thể tạo tài khoản, kèm lý do để giáo viên sửa file nhập. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudentImportSkippedDTO {
    private int row;
    private String name;
    private String studentId;
    private String reason;
}
