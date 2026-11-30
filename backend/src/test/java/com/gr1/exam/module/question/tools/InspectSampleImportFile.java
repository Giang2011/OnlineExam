package com.gr1.exam.module.question.tools;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFPicture;
import org.apache.poi.xssf.usermodel.XSSFShape;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;

/** In nội dung + vị trí ảnh của file Excel mẫu để kiểm tra bằng mắt. */
public final class InspectSampleImportFile {

    private InspectSampleImportFile() {
    }

    public static void main(String[] args) throws Exception {
        File file = new File(args.length > 0 ? args[0] : "sample-import-cau-hoi.xlsx");
        try (XSSFWorkbook workbook = new XSSFWorkbook(file)) {
            for (int s = 0; s < workbook.getNumberOfSheets(); s++) {
                Sheet sheet = workbook.getSheetAt(s);
                System.out.println("=== Sheet: " + sheet.getSheetName() + " ===");
                for (int r = 0; r <= sheet.getLastRowNum(); r++) {
                    Row row = sheet.getRow(r);
                    if (row == null) continue;
                    StringBuilder line = new StringBuilder("row " + (r + 1) + ": ");
                    for (int c = 0; c < row.getLastCellNum(); c++) {
                        Cell cell = row.getCell(c);
                        String value = cell == null ? "" : cell.toString();
                        line.append("[").append(value).append("] ");
                    }
                    System.out.println(line);
                }
                XSSFDrawing drawing = (XSSFDrawing) sheet.getDrawingPatriarch();
                if (drawing == null) continue;
                for (XSSFShape shape : drawing.getShapes()) {
                    if (!(shape instanceof XSSFPicture picture)) continue;
                    System.out.println("  ANH tai hang " + (picture.getClientAnchor().getRow1() + 1)
                            + ", cot " + (picture.getClientAnchor().getCol1() + 1)
                            + ", kich thuoc " + picture.getPictureData().getData().length + " bytes");
                }
            }
        }
    }
}
