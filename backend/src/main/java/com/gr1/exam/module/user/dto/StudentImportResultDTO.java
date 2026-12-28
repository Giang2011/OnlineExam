package com.gr1.exam.module.user.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Tổng kết luồng import tài khoản học sinh từ Excel. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudentImportResultDTO {
    private int createdCount;
    private int skippedCount;
    private List<StudentImportCreatedDTO> created;
    private List<StudentImportSkippedDTO> skipped;
}
