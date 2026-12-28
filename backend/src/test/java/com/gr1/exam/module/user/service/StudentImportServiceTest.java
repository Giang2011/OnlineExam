package com.gr1.exam.module.user.service;

import com.gr1.exam.core.exception.BadRequestException;
import com.gr1.exam.module.user.dto.StudentImportResultDTO;
import com.gr1.exam.module.user.entity.User;
import com.gr1.exam.module.user.repository.UserRepository;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentImportServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    private final PasswordEncoder bcryptEncoder = new BCryptPasswordEncoder();

    @InjectMocks
    private StudentImportService service;

    @Test
    void importStudents_shouldCreateValidRowsAndReportSkippedRows() throws Exception {
        when(userRepository.existsByStudentId(anyString())).thenAnswer(invocation ->
                "20210002".equals(invocation.getArgument(0)));
        when(passwordEncoder.encode(anyString()))
                .thenAnswer(invocation -> bcryptEncoder.encode(invocation.getArgument(0)));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        byte[] input = buildInputWorkbook(new String[][]{
                {"Nguyễn Văn A", "20210001"},
                {"", "20210009"},
                {"Nguyễn Văn B", ""},
                {"Nguyễn Văn C", "20210002"},
                {"Trần Thị D", "20210001"},
                {"Lê Văn E", "20210003"},
        });
        MockMultipartFile file = multipartFile(input);

        StudentImportResultDTO result = service.importStudents(file);

        assertThat(result.getCreatedCount()).isEqualTo(2);
        assertThat(result.getSkippedCount()).isEqualTo(4);
        assertThat(result.getCreated()).extracting("studentId").containsExactly("20210001", "20210003");
        assertThat(result.getSkipped()).extracting("reason").containsExactly(
                "Thiếu họ tên.",
                "Thiếu MSSV.",
                "MSSV đã tồn tại trong hệ thống.",
                "MSSV bị trùng trong file."
        );

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository, times(2)).save(captor.capture());
        List<User> saved = captor.getAllValues();
        assertThat(saved).extracting(User::getRole).containsOnly(User.Role.STUDENT);
        assertThat(saved.get(0).getName()).isEqualTo("Nguyễn Văn A");
        assertThat(bcryptEncoder.matches(result.getCreated().get(0).getPassword(), saved.get(0).getPassword()))
                .isTrue();
        assertThat(bcryptEncoder.matches(result.getCreated().get(1).getPassword(), saved.get(1).getPassword()))
                .isTrue();

        byte[] output = service.buildResultWorkbook(result);
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(output))) {
            assertThat(workbook.getNumberOfSheets()).isEqualTo(2);
            assertThat(workbook.getSheetName(0)).isEqualTo("Tài khoản");
            assertThat(workbook.getSheetName(1)).isEqualTo("Bỏ qua");
            Sheet createdSheet = workbook.getSheet("Tài khoản");
            assertThat(readRow(createdSheet, 0)).containsExactly("Họ tên", "MSSV", "Tài khoản", "Mật khẩu");
            assertThat(readRow(createdSheet, 1))
                    .containsExactly("Nguyễn Văn A", "20210001",
                            result.getCreated().get(0).getUsername(), result.getCreated().get(0).getPassword());
            Sheet skippedSheet = workbook.getSheet("Bỏ qua");
            assertThat(readRow(skippedSheet, 0)).containsExactly("Dòng", "Họ tên", "MSSV", "Lý do");
            assertThat(readRow(skippedSheet, 1)).containsExactly("3", "", "20210009", "Thiếu họ tên.");
            assertThat(readRow(skippedSheet, 4)).containsExactly("6", "Trần Thị D", "20210001", "MSSV bị trùng trong file.");
        }
    }

    @Test
    void importStudents_shouldRejectNonExcelFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "students.csv", "text/csv", "name,mssv".getBytes());

        assertThatThrownBy(() -> service.importStudents(file))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining(".xlsx");
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void importStudents_shouldRejectEmptyStudentList() throws Exception {
        MockMultipartFile file = multipartFile(buildInputWorkbook(new String[0][]));

        assertThatThrownBy(() -> service.importStudents(file))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("không có học sinh nào");
    }

    @Test
    void importStudents_shouldSkipRowWhenUsernameGenerationExhausted() throws Exception {
        when(userRepository.existsByUsername(anyString())).thenReturn(true);
        when(userRepository.existsByStudentId("20210005")).thenReturn(false);

        MockMultipartFile file = multipartFile(buildInputWorkbook(new String[][]{
                {"Phạm Văn F", "20210005"},
        }));

        StudentImportResultDTO result = service.importStudents(file);

        assertThat(result.getCreatedCount()).isZero();
        assertThat(result.getSkippedCount()).isEqualTo(1);
        assertThat(result.getSkipped().get(0).getReason())
                .isEqualTo("Không thể sinh tên đăng nhập duy nhất. Vui lòng thử lại.");
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void buildTemplate_shouldContainTwoColumnsAndGuide() throws Exception {
        byte[] template = service.buildTemplate();
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(template))) {
            assertThat(workbook.getNumberOfSheets()).isEqualTo(2);
            assertThat(workbook.getSheetName(0)).isEqualTo("Học sinh");
            assertThat(workbook.getSheetName(1)).isEqualTo("Hướng dẫn");
            assertThat(readRow(workbook.getSheet("Học sinh"), 0)).containsExactly("Họ tên", "MSSV");
            assertThat(readRow(workbook.getSheet("Học sinh"), 1)).containsExactly("Nguyễn Văn A", "20210001");
        }
    }

    private MockMultipartFile multipartFile(byte[] content) {
        return new MockMultipartFile("file", "hoc-sinh.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", content);
    }

    private byte[] buildInputWorkbook(String[][] rows) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Học sinh");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("Họ tên");
            header.createCell(1).setCellValue("MSSV");
            for (int i = 0; i < rows.length; i++) {
                Row row = sheet.createRow(i + 1);
                for (int c = 0; c < rows[i].length; c++) {
                    Cell cell = row.createCell(c);
                    if (!rows[i][c].isEmpty()) {
                        cell.setCellValue(rows[i][c]);
                    }
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private List<String> readRow(Sheet sheet, int rowIndex) {
        Row row = sheet.getRow(rowIndex);
        if (row == null) return List.of();
        int last = Math.max(row.getLastCellNum(), 0);
        DataFormatter formatter = new DataFormatter(Locale.ROOT);
        java.util.List<String> values = new java.util.ArrayList<>();
        for (int c = 0; c < last; c++) {
            Cell cell = row.getCell(c);
            values.add(cell == null ? "" : formatter.formatCellValue(cell));
        }
        return values;
    }
}
