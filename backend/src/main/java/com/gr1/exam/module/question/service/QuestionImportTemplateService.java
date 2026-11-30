package com.gr1.exam.module.question.service;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

@Service
public class QuestionImportTemplateService {

    private static final String SHEET_QUESTIONS = "Câu hỏi";
    private static final String SHEET_ANSWERS = "Đáp án";
    private static final String SHEET_GUIDE = "Hướng dẫn";

    private static final String[] QUESTION_HEADERS = {"Mã", "Môn học", "Chương", "Nội dung", "Ảnh"};
    private static final String[] ANSWER_HEADERS = {"Mã", "Nội dung", "Đúng/Sai", "Ảnh"};

    public byte[] buildTemplate() {
        try (Workbook workbook = new XSSFWorkbook()) {
            CellStyle headerStyle = createHeaderStyle(workbook);

            Sheet questionSheet = workbook.createSheet(SHEET_QUESTIONS);
            writeHeader(questionSheet, QUESTION_HEADERS, headerStyle);
            Row questionExample = questionSheet.createRow(1);
            questionExample.createCell(0).setCellValue("C001");
            questionExample.createCell(1).setCellValue("Toán 12");
            questionExample.createCell(2).setCellValue("Chương 1 - Hàm số");
            questionExample.createCell(3).setCellValue("Đạo hàm của hàm số y = x² là gì?");
            for (int c = 0; c < 5; c++) questionSheet.setColumnWidth(c, 6000);

            Sheet answerSheet = workbook.createSheet(SHEET_ANSWERS);
            writeHeader(answerSheet, ANSWER_HEADERS, headerStyle);
            String[][] samples = {
                    {"C001", "2x", "Sai"},
                    {"C001", "2x²", "Đúng"},
                    {"C001", "x²", "Sai"},
            };
            for (int i = 0; i < samples.length; i++) {
                Row row = answerSheet.createRow(i + 1);
                for (int c = 0; c < samples[i].length; c++) row.createCell(c).setCellValue(samples[i][c]);
            }
            for (int c = 0; c < 4; c++) answerSheet.setColumnWidth(c, 6000);

            Sheet guide = workbook.createSheet(SHEET_GUIDE);
            String[] lines = {
                    "HƯỚNG DẪN NHẬP CÂU HỎI TỪ EXCEL",
                    "",
                    "1. Mỗi dòng trong sheet \"Câu hỏi\" là một câu hỏi.",
                    "2. Mỗi dòng trong sheet \"Đáp án\" là một phương án; các dòng cùng Mã được gom thành một câu.",
                    "3. Mã câu hỏi do bạn tự đặt (VD: C001) và phải trùng nhau ở cả hai sheet.",
                    "4. Thứ tự các dòng cùng Mã trong sheet \"Đáp án\" là thứ tự phương án A, B, C...",
                    "5. Mỗi câu cần ít nhất 2 đáp án và ít nhất 1 đáp án có giá trị \"Đúng\".",
                    "6. Môn học và chương sẽ được tạo mới nếu chưa có trong hệ thống.",
                    "7. Để thêm ảnh, copy ảnh vào đúng ô trong cột \"Ảnh\"; mỗi ô chỉ nhận một ảnh.",
                    "8. Không xoá hoặc đổi tên hai sheet \"Câu hỏi\" và \"Đáp án\".",
                    "9. Nếu có lỗi, hệ thống không lưu câu nào và sẽ báo cụ thể số dòng cần sửa.",
            };
            for (int i = 0; i < lines.length; i++) {
                Row row = guide.createRow(i);
                row.createCell(0).setCellValue(lines[i]);
            }
            guide.setColumnWidth(0, 24000);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Không tạo được file Excel mẫu", e);
        }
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
        Row row = sheet.createRow(0);
        for (int c = 0; c < headers.length; c++) {
            Cell cell = row.createCell(c);
            cell.setCellValue(headers[c]);
            cell.setCellStyle(style);
        }
    }
}
