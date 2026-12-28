package com.gr1.exam.module.user.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Một tài khoản học sinh được tạo từ file Excel, kèm mật khẩu plain text để xuất ra file kết quả. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudentImportCreatedDTO {
    private int row;
    private String name;
    private String studentId;
    private String username;
    private String password;
}
