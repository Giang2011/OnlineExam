package com.gr1.exam.module.user.service;

import com.gr1.exam.core.exception.BadRequestException;
import com.gr1.exam.core.utils.CredentialGenerator;
import com.gr1.exam.module.user.dto.StudentImportCreatedDTO;
import com.gr1.exam.module.user.dto.StudentImportResultDTO;
import com.gr1.exam.module.user.dto.StudentImportSkippedDTO;
import com.gr1.exam.module.user.entity.User;
import com.gr1.exam.module.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Import hàng loạt tài khoản học sinh từ Excel và xuất file chứa tài khoản, mật khẩu vừa sinh. */
@Service
@RequiredArgsConstructor
public class StudentImportService {

    private static final String SHEET_STUDENTS = "Học sinh";
    private static final String SHEET_GUIDE = "Hướng dẫn";
    private static final String SHEET_CREATED = "Tài khoản";
    private static final String SHEET_SKIPPED = "Bỏ qua";

    private static final String[] STUDENT_HEADERS = {"Họ tên", "MSSV"};
    private static final String[] CREATED_HEADERS = {"Họ tên", "MSSV", "Tài khoản", "Mật khẩu"};
    private static final String[] SKIPPED_HEADERS = {"Dòng", "Họ tên", "MSSV", "Lý do"};

    private static final int MAX_ROWS = 500;
    private static final int MAX_USERNAME_GENERATION_ATTEMPTS = 10;
    private static final int HEADER_ROW_INDEX = 0;
    private static final int DATA_START_ROW_INDEX = 1;
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /** File mẫu chỉ gồm 2 cột: Họ tên và MSSV để giáo viên điền danh sách lớp. */
    public byte[] buildTemplate() {
        try (Workbook workbook = new XSSFWorkbook()) {
            CellStyle headerStyle = createHeaderStyle(workbook);

            Sheet studentSheet = workbook.createSheet(SHEET_STUDENTS);
            writeHeader(studentSheet, STUDENT_HEADERS, headerStyle);
            Row example = studentSheet.createRow(DATA_START_ROW_INDEX);
            example.createCell(0).setCellValue("Nguyễn Văn A");
            example.createCell(1).setCellValue("20210001");
            studentSheet.setColumnWidth(0, 9000);
            studentSheet.setColumnWidth(1, 6000);

            Sheet guide = workbook.createSheet(SHEET_GUIDE);
            String[] lines = {
                    "HƯỚNG DẪN NHẬP DANH SÁCH HỌC SINH TỪ EXCEL",
                    "",
                    "1. Điền họ tên và mã số sinh viên vào sheet \"Học sinh\", mỗi dòng là một học sinh.",
                    "2. Hệ thống tự tạo tài khoản và mật khẩu cho từng học sinh, không cần điền ở file mẫu.",
                    "3. Dòng thiếu họ tên hoặc MSSV, MSSV trùng trong file hoặc trùng tài khoản hiện có sẽ được bỏ qua.",
                    "4. Sau khi nhập, tải file kết quả để xem tài khoản và mật khẩu; mật khẩu chỉ hiển thị một lần.",
                    "5. Tối đa " + MAX_ROWS + " học sinh mỗi lần nhập. Không đổi tên sheet \"Học sinh\".",
            };
            for (int i = 0; i < lines.length; i++) {
                Row row = guide.createRow(i);
                row.createCell(0).setCellValue(lines[i]);
            }
            guide.setColumnWidth(0, 24000);

            return toBytes(workbook);
        } catch (IOException e) {
            throw new UncheckedIOException("Không tạo được file Excel mẫu", e);
        }
    }

    /**
     * Tạo tài khoản từng dòng độc lập: dòng hợp lệ được lưu, dòng lỗi/trùng được ghi nhận để báo cáo.
     * Mật khẩu plain text chỉ tồn tại trong kết quả trả về để ghi vào file tải xuống.
     */
    @Transactional
    public StudentImportResultDTO importStudents(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Vui lòng chọn file Excel (.xlsx).");
        }
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || !originalFilename.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw new BadRequestException("Chỉ hỗ trợ file Excel định dạng .xlsx.");
        }

        List<StudentImportCreatedDTO> created = new ArrayList<>();
        List<StudentImportSkippedDTO> skipped = new ArrayList<>();
        Set<String> seenStudentIds = new HashSet<>();

        try (InputStream input = file.getInputStream(); XSSFWorkbook workbook = new XSSFWorkbook(input)) {
            Sheet sheet = workbook.getSheet(SHEET_STUDENTS);
            if (sheet == null) {
                sheet = workbook.getSheetAt(0);
            }
            if (sheet == null) {
                throw new BadRequestException("File Excel không có sheet dữ liệu.");
            }

            DataFormatter formatter = new DataFormatter(Locale.ROOT);
            int[] columns = detectColumns(sheet.getRow(HEADER_ROW_INDEX), formatter);
            int dataRowCount = 0;

            for (int rowIndex = DATA_START_ROW_INDEX; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                String name = normalizeName(readCell(row, columns[0], formatter));
                String studentId = readCell(row, columns[1], formatter);
                if (name.isEmpty() && studentId.isEmpty()) {
                    continue;
                }
                dataRowCount++;
                if (dataRowCount > MAX_ROWS) {
                    throw new BadRequestException("File có quá " + MAX_ROWS + " học sinh. Vui lòng chia nhỏ file.");
                }

                int excelRow = rowIndex + 1;
                if (name.isEmpty()) {
                    skipped.add(skippedRow(excelRow, name, studentId, "Thiếu họ tên."));
                    continue;
                }
                if (studentId.isEmpty()) {
                    skipped.add(skippedRow(excelRow, name, studentId, "Thiếu MSSV."));
                    continue;
                }

                String studentIdKey = studentId.toLowerCase(Locale.ROOT);
                if (seenStudentIds.contains(studentIdKey)) {
                    skipped.add(skippedRow(excelRow, name, studentId, "MSSV bị trùng trong file."));
                    continue;
                }
                if (userRepository.existsByStudentId(studentId)) {
                    skipped.add(skippedRow(excelRow, name, studentId, "MSSV đã tồn tại trong hệ thống."));
                    continue;
                }

                String username = generateUniqueRandomUsername();
                if (username == null) {
                    skipped.add(skippedRow(excelRow, name, studentId,
                            "Không thể sinh tên đăng nhập duy nhất. Vui lòng thử lại."));
                    continue;
                }

                String plainPassword = CredentialGenerator.randomPassword();
                User user = User.builder()
                        .username(username)
                        .name(name)
                        .studentId(studentId)
                        .password(passwordEncoder.encode(plainPassword))
                        .role(User.Role.STUDENT)
                        .build();
                userRepository.save(user);

                seenStudentIds.add(studentIdKey);
                created.add(StudentImportCreatedDTO.builder()
                        .row(excelRow)
                        .name(name)
                        .studentId(studentId)
                        .username(username)
                        .password(plainPassword)
                        .build());
            }

            if (dataRowCount == 0) {
                throw new BadRequestException("File không có học sinh nào để import.");
            }
        } catch (IOException e) {
            throw new BadRequestException("Không đọc được file Excel: " + e.getMessage());
        } catch (BadRequestException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new BadRequestException("File Excel không hợp lệ: " + e.getMessage());
        }

        return StudentImportResultDTO.builder()
                .createdCount(created.size())
                .skippedCount(skipped.size())
                .created(created)
                .skipped(skipped)
                .build();
    }

    /** Xuất file kết quả: sheet tài khoản tạo mới + sheet báo cáo các dòng đã bỏ qua. */
    public byte[] buildResultWorkbook(StudentImportResultDTO result) {
        try (Workbook workbook = new XSSFWorkbook()) {
            CellStyle headerStyle = createHeaderStyle(workbook);

            Sheet createdSheet = workbook.createSheet(SHEET_CREATED);
            writeHeader(createdSheet, CREATED_HEADERS, headerStyle);
            for (int i = 0; i < result.getCreated().size(); i++) {
                StudentImportCreatedDTO item = result.getCreated().get(i);
                Row row = createdSheet.createRow(i + 1);
                row.createCell(0).setCellValue(item.getName());
                row.createCell(1).setCellValue(item.getStudentId());
                row.createCell(2).setCellValue(item.getUsername());
                row.createCell(3).setCellValue(item.getPassword());
            }
            setColumnWidths(createdSheet, new int[]{9000, 6000, 7000, 7000});

            Sheet skippedSheet = workbook.createSheet(SHEET_SKIPPED);
            writeHeader(skippedSheet, SKIPPED_HEADERS, headerStyle);
            for (int i = 0; i < result.getSkipped().size(); i++) {
                StudentImportSkippedDTO item = result.getSkipped().get(i);
                Row row = skippedSheet.createRow(i + 1);
                row.createCell(0).setCellValue(item.getRow());
                row.createCell(1).setCellValue(item.getName());
                row.createCell(2).setCellValue(item.getStudentId());
                row.createCell(3).setCellValue(item.getReason());
            }
            setColumnWidths(skippedSheet, new int[]{2500, 9000, 6000, 11000});

            return toBytes(workbook);
        } catch (IOException e) {
            throw new UncheckedIOException("Không tạo được file Excel kết quả", e);
        }
    }

    private int[] detectColumns(Row headerRow, DataFormatter formatter) {
        if (headerRow == null) {
            return new int[]{0, 1};
        }
        int nameColumn = -1;
        int studentIdColumn = -1;
        for (Cell cell : headerRow) {
            String key = normalizeHeader(readCell(headerRow, cell.getColumnIndex(), formatter));
            if (nameColumn < 0 && (key.equals("hoten") || key.equals("ten"))) {
                nameColumn = cell.getColumnIndex();
            } else if (studentIdColumn < 0
                    && (key.equals("mssv") || key.equals("masosinhvien") || key.equals("masv"))) {
                studentIdColumn = cell.getColumnIndex();
            }
        }
        if (nameColumn >= 0 && studentIdColumn >= 0 && nameColumn != studentIdColumn) {
            return new int[]{nameColumn, studentIdColumn};
        }
        return new int[]{0, 1};
    }

    private String readCell(Row row, int columnIndex, DataFormatter formatter) {
        if (row == null) return "";
        Cell cell = row.getCell(columnIndex);
        if (cell == null) return "";
        if (cell.getCellType() == CellType.NUMERIC) {
            double value = cell.getNumericCellValue();
            if (value == Math.rint(value) && Math.abs(value) < 1e15) {
                return String.valueOf((long) value);
            }
        }
        return formatter.formatCellValue(cell).trim();
    }

    private String normalizeName(String value) {
        return WHITESPACE.matcher(value.trim()).replaceAll(" ");
    }

    private String normalizeHeader(String value) {
        String stripped = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        return NON_ALNUM.matcher(stripped).replaceAll("");
    }

    private String generateUniqueRandomUsername() {
        for (int i = 0; i < MAX_USERNAME_GENERATION_ATTEMPTS; i++) {
            String candidate = CredentialGenerator.randomUsername();
            if (!userRepository.existsByUsername(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private StudentImportSkippedDTO skippedRow(int row, String name, String studentId, String reason) {
        return StudentImportSkippedDTO.builder()
                .row(row)
                .name(name)
                .studentId(studentId)
                .reason(reason)
                .build();
    }

    private CellStyle createHeaderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        return style;
    }

    private void writeHeader(Sheet sheet, String[] headers, CellStyle style) {
        Row row = sheet.createRow(HEADER_ROW_INDEX);
        for (int c = 0; c < headers.length; c++) {
            Cell cell = row.createCell(c);
            cell.setCellValue(headers[c]);
            cell.setCellStyle(style);
        }
    }

    private void setColumnWidths(Sheet sheet, int[] widths) {
        for (int c = 0; c < widths.length; c++) {
            sheet.setColumnWidth(c, widths[c]);
        }
    }

    private byte[] toBytes(Workbook workbook) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        workbook.write(out);
        return out.toByteArray();
    }
}
