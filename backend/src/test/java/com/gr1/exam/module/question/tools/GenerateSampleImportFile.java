package com.gr1.exam.module.question.tools;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;

/**
 * Sinh file Excel mẫu (có ảnh nhúng) để test tay tính năng import câu hỏi.
 *
 * <p>Chạy: {@code mvnw.cmd exec:java -Dexec.mainClass=com.gr1.exam.module.question.tools.GenerateSampleImportFile
 * -Dexec.args="<đường dẫn file .xlsx>"}
 */
public final class GenerateSampleImportFile {

    private GenerateSampleImportFile() {
    }

    public static void main(String[] args) throws Exception {
        File target = new File(args.length > 0 ? args[0] : "sample-import-cau-hoi.xlsx");
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet questions = workbook.createSheet("Câu hỏi");
            Sheet answers = workbook.createSheet("Đáp án");

            writeQuestion(workbook, questions, 1, "C001", "Toán 12", "Chương 1 - Hàm số",
                    "Đồ thị nào dưới đây là hàm số bậc hai?", "Hinh vuong");
            writeQuestion(workbook, questions, 2, "C002", "Toán 12", "Chương 1 - Hàm số",
                    "Hình này có bao nhiêu đỉnh?", "Hinh tam giac");
            writeQuestion(workbook, questions, 3, "C003", "Toán 12", "Chương 2 - Lượng giác",
                    "Tính giá trị của biểu thức sau.", null);

            writeAnswer(workbook, answers, 1, "C001", "1", "Sai", null);
            writeAnswer(workbook, answers, 2, "C001", "2", "Đúng", "Hinh tron");
            writeAnswer(workbook, answers, 3, "C001", "3", "Sai", null);
            writeAnswer(workbook, answers, 4, "C002", "3 đỉnh", "Đúng", null);
            writeAnswer(workbook, answers, 5, "C002", "4 đỉnh", "Sai", null);
            writeAnswer(workbook, answers, 6, "C003", "2", "Đúng", null);
            writeAnswer(workbook, answers, 7, "C003", "3", "Sai", null);

            try (FileOutputStream out = new FileOutputStream(target)) {
                workbook.write(out);
            }
        }
        System.out.println("Đã tạo file mẫu: " + target.getAbsolutePath());
    }

    private static void writeQuestion(XSSFWorkbook workbook, Sheet sheet, int rowIndex, String code,
            String subject, String chapter, String content, String imageKind) throws Exception {
        Row row = sheet.createRow(rowIndex);
        row.createCell(0).setCellValue(code);
        row.createCell(1).setCellValue(subject);
        row.createCell(2).setCellValue(chapter);
        row.createCell(3).setCellValue(content);
        if (imageKind != null) {
            addImage(workbook, sheet, rowIndex, 4, drawShape(imageKind));
        }
    }

    private static void writeAnswer(XSSFWorkbook workbook, Sheet sheet, int rowIndex, String code,
            String content, String correct, String imageKind) throws Exception {
        Row row = sheet.createRow(rowIndex);
        row.createCell(0).setCellValue(code);
        row.createCell(1).setCellValue(content);
        row.createCell(2).setCellValue(correct);
        if (imageKind != null) {
            addImage(workbook, sheet, rowIndex, 3, drawShape(imageKind));
        }
    }

    private static void addImage(XSSFWorkbook workbook, Sheet sheet, int rowIndex, int column, byte[] png)
            throws Exception {
        int pictureIndex = workbook.addPicture(png, XSSFWorkbook.PICTURE_TYPE_PNG);
        XSSFDrawing drawing = (XSSFDrawing) sheet.createDrawingPatriarch();
        XSSFClientAnchor anchor = new XSSFClientAnchor(0, 0, 0, 0,
                (short) column, rowIndex, (short) (column + 1), rowIndex + 1);
        drawing.createPicture(anchor, pictureIndex);
    }

    private static byte[] drawShape(String kind) throws Exception {
        int size = 120;
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, size, size);
        g.setColor(new Color(37, 99, 235));
        g.setStroke(new java.awt.BasicStroke(4f));

        if ("Hinh vuong".equals(kind)) {
            g.drawRect(20, 20, size - 40, size - 40);
        } else if ("Hinh tam giac".equals(kind)) {
            g.drawPolygon(new int[]{size / 2, size - 25, 25},
                    new int[]{20, size - 25, size - 25}, 3);
        } else {
            g.drawOval(20, 20, size - 40, size - 40);
        }
        g.setColor(Color.DARK_GRAY);
        g.setFont(new Font("SansSerif", Font.BOLD, 14));
        g.drawString(kind, 14, size - 8);
        g.dispose();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
