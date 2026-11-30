package com.gr1.exam.module.question.service;

import com.gr1.exam.core.exception.BadRequestException;
import com.gr1.exam.module.question.dto.QuestionImportErrorDTO;
import com.gr1.exam.module.question.dto.QuestionImportResultDTO;
import com.gr1.exam.module.question.dto.QuestionImportRowDTO;
import com.gr1.exam.module.question.entity.Answer;
import com.gr1.exam.module.question.entity.Chapter;
import com.gr1.exam.module.question.entity.Question;
import com.gr1.exam.module.question.entity.Subject;
import com.gr1.exam.module.question.repository.ChapterRepository;
import com.gr1.exam.module.question.repository.QuestionRepository;
import com.gr1.exam.module.question.repository.SubjectRepository;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFPicture;
import org.apache.poi.xssf.usermodel.XSSFShape;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class QuestionImportService {

    private static final String SHEET_QUESTIONS = "Câu hỏi";
    private static final String SHEET_ANSWERS = "Đáp án";
    private static final int MAX_QUESTIONS = 500;
    private static final int HEADER_ROW = 1;
    private static final int DATA_START_ROW = 2;

    private final QuestionRepository questionRepository;
    private final SubjectRepository subjectRepository;
    private final ChapterRepository chapterRepository;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    /** Import toàn bộ hoặc không import gì: lỗi ở bất kỳ dòng nào → không ghi DB. */
    @Transactional
    public QuestionImportResultDTO importQuestions(MultipartFile file) {
        List<QuestionImportErrorDTO> errors = new ArrayList<>();
        List<QuestionImportRowDTO> rows;

        try (InputStream input = file.getInputStream(); XSSFWorkbook workbook = new XSSFWorkbook(input)) {
            rows = parseWorkbook(workbook, errors);
        } catch (IOException e) {
            throw new BadRequestException("Không đọc được file Excel: " + e.getMessage());
        } catch (RuntimeException e) {
            if (e instanceof BadRequestException) throw e;
            throw new BadRequestException("File Excel không hợp lệ: " + e.getMessage());
        }

        validateRows(rows, errors);

        if (!errors.isEmpty()) {
            String message = errors.size() == 1
                    ? "File có 1 lỗi. Vui lòng sửa và tải lại."
                    : "File có " + errors.size() + " lỗi. Vui lòng sửa và tải lại.";
            throw new BadRequestException(message, errors);
        }

        if (rows.isEmpty()) {
            throw new BadRequestException("File không có câu hỏi nào để import.", List.of());
        }

        return saveRows(rows);
    }

    private List<QuestionImportRowDTO> parseWorkbook(XSSFWorkbook workbook, List<QuestionImportErrorDTO> errors) {
        Sheet questionSheet = workbook.getSheet(SHEET_QUESTIONS);
        Sheet answerSheet = workbook.getSheet(SHEET_ANSWERS);

        if (questionSheet == null || answerSheet == null) {
            errors.add(error(SHEET_QUESTIONS, HEADER_ROW, "File",
                    "File phải có đúng 2 sheet: \"Câu hỏi\" và \"Đáp án\"."));
            return List.of();
        }

        DataFormatter formatter = new DataFormatter(Locale.ROOT);
        Map<String, Map<Integer, byte[]>> questionImagesByCode = readImages(questionSheet, 0, errors);
        Map<String, Map<Integer, byte[]>> answerImagesByCode = readImages(answerSheet, 2, errors);

        Map<String, QuestionImportRowDTO> rowsByCode = new LinkedHashMap<>();
        int lastQuestionRow = questionSheet.getLastRowNum();

        for (int r = DATA_START_ROW; r <= lastQuestionRow; r++) {
            Row row = questionSheet.getRow(r);
            if (row == null || isBlankRow(row, 5)) continue;
            if (rowsByCode.size() >= MAX_QUESTIONS) {
                errors.add(error(SHEET_QUESTIONS, r + 1, "Mã",
                        "Mỗi lần import tối đa " + MAX_QUESTIONS + " câu hỏi."));
                break;
            }

            String code = cellText(row.getCell(0), formatter);
            String subjectName = cellText(row.getCell(1), formatter);
            String chapterName = cellText(row.getCell(2), formatter);
            String content = cellText(row.getCell(3), formatter);

            Map<Integer, byte[]> images = questionImagesByCode.getOrDefault(code, Map.of());
            byte[] imageBytes = images.get(0);
            QuestionImportRowDTO item = QuestionImportRowDTO.builder()
                    .row(r + 1)
                    .code(code)
                    .subjectName(subjectName)
                    .chapterName(chapterName)
                    .content(content)
                    .imageBytes(imageBytes)
                    .imageExtension(imageBytes != null ? ".png" : null)
                    .answers(new ArrayList<>())
                    .build();

            if (rowsByCode.putIfAbsent(normalize(code), item) != null) {
                errors.add(error(SHEET_QUESTIONS, r + 1, "Mã", "Mã câu hỏi bị trùng: " + code));
            }
        }

        int lastAnswerRow = answerSheet.getLastRowNum();
        for (int r = DATA_START_ROW; r <= lastAnswerRow; r++) {
            Row row = answerSheet.getRow(r);
            if (row == null || isBlankRow(row, 4)) continue;

            String code = cellText(row.getCell(0), formatter);
            String content = cellText(row.getCell(1), formatter);
            String correctText = cellText(row.getCell(2), formatter);
            Map<Integer, byte[]> images = answerImagesByCode.getOrDefault(code, Map.of());
            byte[] imageBytes = images.get(0);

            QuestionImportRowDTO.AnswerImportRowDTO answer = QuestionImportRowDTO.AnswerImportRowDTO.builder()
                    .row(r + 1)
                    .content(content)
                    .correct(isCorrect(correctText))
                    .imageBytes(imageBytes)
                    .imageExtension(imageBytes != null ? ".png" : null)
                    .build();

            QuestionImportRowDTO question = rowsByCode.get(normalize(code));
            if (question == null) {
                errors.add(error(SHEET_ANSWERS, r + 1, "Mã",
                        "Không tìm thấy câu hỏi có mã \"" + code + "\" trong sheet \"Câu hỏi\"."));
                continue;
            }
            question.getAnswers().add(answer);
        }

        return new ArrayList<>(rowsByCode.values());
    }

    private void validateRows(List<QuestionImportRowDTO> rows, List<QuestionImportErrorDTO> errors) {
        for (QuestionImportRowDTO row : rows) {
            if (row.getCode().isBlank()) {
                errors.add(error(SHEET_QUESTIONS, row.getRow(), "Mã", "Mã câu hỏi không được để trống."));
            }
            if (row.getSubjectName().isBlank()) {
                errors.add(error(SHEET_QUESTIONS, row.getRow(), "Môn học", "Môn học không được để trống."));
            }
            if (row.getChapterName().isBlank()) {
                errors.add(error(SHEET_QUESTIONS, row.getRow(), "Chương", "Chương không được để trống."));
            }
            if (row.getContent().isBlank()) {
                errors.add(error(SHEET_QUESTIONS, row.getRow(), "Nội dung", "Nội dung câu hỏi không được để trống."));
            }
            if (row.getAnswers().isEmpty()) {
                errors.add(error(SHEET_ANSWERS, row.getRow(), "Đáp án",
                        "Câu hỏi \"" + row.getCode() + "\" phải có ít nhất 2 đáp án."));
            } else {
                if (row.getAnswers().size() < 2) {
                    errors.add(error(SHEET_ANSWERS, row.getAnswers().get(0).getRow(), "Đáp án",
                            "Câu hỏi phải có ít nhất 2 đáp án."));
                }
                boolean hasCorrect = row.getAnswers().stream().anyMatch(QuestionImportRowDTO.AnswerImportRowDTO::isCorrect);
                if (!hasCorrect) {
                    errors.add(error(SHEET_ANSWERS, row.getAnswers().get(0).getRow(), "Đúng/Sai",
                            "Câu hỏi phải có ít nhất 1 đáp án đúng."));
                }
                for (QuestionImportRowDTO.AnswerImportRowDTO answer : row.getAnswers()) {
                    if (answer.getContent().isBlank() && answer.getImageBytes() == null) {
                        errors.add(error(SHEET_ANSWERS, answer.getRow(), "Nội dung",
                                "Đáp án không được để trống."));
                    }
                }
            }
        }
    }

    private QuestionImportResultDTO saveRows(List<QuestionImportRowDTO> rows) {
        int createdSubjects = 0;
        int createdChapters = 0;
        Map<String, Subject> subjects = new HashMap<>();
        Map<String, Chapter> chapters = new HashMap<>();

        for (QuestionImportRowDTO row : rows) {
            String subjectKey = normalize(row.getSubjectName());
            Subject subject = subjects.get(subjectKey);
            if (subject == null) {
                subject = subjectRepository.findFirstByDeletedFalseAndNameIgnoreCase(row.getSubjectName().trim())
                        .orElseGet(() -> {
                            Subject created = Subject.builder().name(row.getSubjectName().trim()).build();
                            return subjectRepository.save(created);
                        });
                subjects.put(subjectKey, subject);
            }

            String chapterKey = subjectKey + "|" + normalize(row.getChapterName());
            Chapter chapter = chapters.get(chapterKey);
            if (chapter == null) {
                final Subject targetSubject = subject;
                chapter = chapterRepository.findFirstByDeletedFalseAndSubjectIdAndNameIgnoreCase(
                                subject.getId(), row.getChapterName().trim())
                        .orElseGet(() -> {
                            Chapter created = Chapter.builder()
                                    .subject(targetSubject)
                                    .name(row.getChapterName().trim())
                                    .build();
                            return chapterRepository.save(created);
                        });
                chapters.put(chapterKey, chapter);
            }

            String questionImageUrl = uploadImage(row.getImageBytes(), "questions");
            Question question = Question.builder()
                    .content(row.getContent().trim())
                    .imageUrl(questionImageUrl)
                    .subject(subject)
                    .chapter(chapter)
                    .answers(new ArrayList<>())
                    .build();

            for (QuestionImportRowDTO.AnswerImportRowDTO answerRow : row.getAnswers()) {
                question.getAnswers().add(Answer.builder()
                        .content(answerRow.getContent().trim())
                        .imageUrl(uploadImage(answerRow.getImageBytes(), "answers"))
                        .isCorrect(answerRow.isCorrect())
                        .question(question)
                        .build());
            }
            questionRepository.save(question);
        }

        return QuestionImportResultDTO.builder()
                .createdQuestionCount(rows.size())
                .createdSubjectCount(createdSubjects)
                .createdChapterCount(createdChapters)
                .errors(List.of())
                .build();
    }

    private String uploadImage(byte[] bytes, String subfolder) {
        if (bytes == null || bytes.length == 0) return null;
        String filename = UUID.randomUUID() + ".png";
        Path targetDir = Paths.get(uploadDir, subfolder);
        try {
            Files.createDirectories(targetDir);
            Path target = targetDir.resolve(filename);
            Files.write(target, bytes);
            return "/uploads/" + subfolder + "/" + filename;
        } catch (IOException e) {
            throw new BadRequestException("Không thể lưu ảnh từ Excel: " + e.getMessage());
        }
    }

    private Map<String, Map<Integer, byte[]>> readImages(
            Sheet sheet, int codeColumn, List<QuestionImportErrorDTO> errors) {
        Map<String, Map<Integer, byte[]>> result = new HashMap<>();
        if (!(sheet instanceof org.apache.poi.xssf.usermodel.XSSFSheet xssfSheet)) return result;
        XSSFDrawing drawing = xssfSheet.getDrawingPatriarch();
        if (drawing == null) return result;

        DataFormatter formatter = new DataFormatter(Locale.ROOT);
        for (XSSFShape shape : drawing.getShapes()) {
            if (!(shape instanceof XSSFPicture picture)) continue;
            XSSFClientAnchor anchor = picture.getClientAnchor();
            if (anchor == null) continue;

            int column = anchor.getCol1();
            int rowIndex = anchor.getRow1() + 1;
            Row row = sheet.getRow(anchor.getRow1());
            if (row == null) continue;
            String code = cellText(row.getCell(codeColumn), formatter);
            if (code.isBlank()) continue;

            Map<Integer, byte[]> perCode = result.computeIfAbsent(normalize(code), key -> new HashMap<>());
            if (perCode.containsKey(column)) {
                errors.add(error(sheet.getSheetName(), rowIndex, "Ảnh",
                        "Mỗi ô chỉ được chứa một ảnh; ảnh thứ hai đã bị bỏ qua."));
                continue;
            }
            perCode.put(column, picture.getPictureData().getData());
        }
        return result;
    }

    private boolean isBlankRow(Row row, int columns) {
        DataFormatter formatter = new DataFormatter(Locale.ROOT);
        for (int c = 0; c < columns; c++) {
            if (!cellText(row.getCell(c), formatter).isBlank()) return false;
        }
        return true;
    }

    private String cellText(Cell cell, DataFormatter formatter) {
        if (cell == null) return "";
        if (cell.getCellType() == CellType.FORMULA) {
            return formatter.formatCellValue(cell).trim();
        }
        return formatter.formatCellValue(cell).trim();
    }

    private boolean isCorrect(String text) {
        String normalized = text.trim().toUpperCase(Locale.ROOT);
        return normalized.equals("ĐÚNG") || normalized.equals("DUNG")
                || normalized.equals("TRUE") || normalized.equals("1")
                || normalized.equals("CÓ") || normalized.equals("CO") || normalized.equals("X");
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private QuestionImportErrorDTO error(String sheet, int row, String field, String message) {
        return QuestionImportErrorDTO.builder()
                .sheet(sheet)
                .row(row)
                .field(field)
                .message(message)
                .build();
    }
}
