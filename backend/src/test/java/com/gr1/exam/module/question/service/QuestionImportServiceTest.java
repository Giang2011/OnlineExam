package com.gr1.exam.module.question.service;

import com.gr1.exam.core.exception.BadRequestException;
import com.gr1.exam.module.question.dto.QuestionImportErrorDTO;
import com.gr1.exam.module.question.dto.QuestionImportResultDTO;
import com.gr1.exam.module.question.entity.Answer;
import com.gr1.exam.module.question.entity.Chapter;
import com.gr1.exam.module.question.entity.Question;
import com.gr1.exam.module.question.entity.Subject;
import com.gr1.exam.module.question.repository.ChapterRepository;
import com.gr1.exam.module.question.repository.QuestionRepository;
import com.gr1.exam.module.question.repository.SubjectRepository;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuestionImportServiceTest {

    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private SubjectRepository subjectRepository;
    @Mock
    private ChapterRepository chapterRepository;

    @InjectMocks
    private QuestionImportService service;

    @Test
    void importQuestions_withEmbeddedImages_shouldSaveImageUrls() throws Exception {
        Path uploadDir = Files.createTempDirectory("exam-import-test");
        ReflectionTestUtils.setField(service, "uploadDir", uploadDir.toString());

        Subject subject = Subject.builder().id(1).name("Toán 12").build();
        Chapter chapter = Chapter.builder().id(2).subject(subject).name("Chương 1").build();
        when(subjectRepository.findFirstByDeletedFalseAndNameIgnoreCase("Toán 12"))
                .thenReturn(Optional.of(subject));
        when(chapterRepository.findFirstByDeletedFalseAndSubjectIdAndNameIgnoreCase(1, "Chương 1"))
                .thenReturn(Optional.of(chapter));
        when(questionRepository.save(any(Question.class))).thenAnswer(invocation -> invocation.getArgument(0));

        byte[] xlsx = buildWorkbookWithEmbeddedImages();
        MockMultipartFile file = new MockMultipartFile("file", "cau-hoi.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx);

        QuestionImportResultDTO result = service.importQuestions(file);

        assertThat(result.getCreatedQuestionCount()).isEqualTo(1);
        assertThat(result.getErrors()).isEmpty();

        ArgumentCaptor<Question> captor = ArgumentCaptor.forClass(Question.class);
        verify(questionRepository).save(captor.capture());
        Question saved = captor.getValue();
        assertThat(saved.getContent()).isEqualTo("Ảnh này là gì?");
        assertThat(saved.getImageUrl()).isNotBlank();
        assertThat(saved.getAnswers()).hasSize(2);

        Answer first = saved.getAnswers().get(0);
        assertThat(first.getIsCorrect()).isTrue();
        assertThat(first.getImageUrl()).isNotBlank();
        assertThat(saved.getAnswers().get(1).getImageUrl()).isNull();

        assertThat(Files.exists(uploadDir.resolve("questions"))).isTrue();
        assertThat(Files.exists(uploadDir.resolve("answers"))).isTrue();
        try (var stream = Files.list(uploadDir.resolve("questions"))) {
            assertThat(stream).hasSize(1);
        }
        try (var stream = Files.list(uploadDir.resolve("answers"))) {
            assertThat(stream).hasSize(1);
        }
    }

    @Test
    void importQuestions_sampleFileWithImages_shouldImportEveryQuestion() throws Exception {
        Path sample = Path.of("..", "sample-import-cau-hoi.xlsx");
        if (!Files.exists(sample)) {
            sample = Path.of("sample-import-cau-hoi.xlsx");
        }
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.exists(sample),
                "Chạy GenerateSampleImportFile trước để sinh file mẫu.");

        Path uploadDir = Files.createTempDirectory("exam-import-sample-test");
        ReflectionTestUtils.setField(service, "uploadDir", uploadDir.toString());

        Subject subject = Subject.builder().id(1).name("Toán 12").build();
        when(subjectRepository.findFirstByDeletedFalseAndNameIgnoreCase(any()))
                .thenReturn(Optional.of(subject));
        when(chapterRepository.findFirstByDeletedFalseAndSubjectIdAndNameIgnoreCase(any(), any()))
                .thenReturn(Optional.empty());
        when(chapterRepository.save(any(Chapter.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(questionRepository.save(any(Question.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MockMultipartFile file = new MockMultipartFile("file", "sample-import-cau-hoi.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                Files.readAllBytes(sample));

        QuestionImportResultDTO result = service.importQuestions(file);

        assertThat(result.getErrors()).isEmpty();
        assertThat(result.getCreatedQuestionCount()).isEqualTo(3);
        assertThat(result.getCreatedSubjectCount()).isZero();
        assertThat(result.getCreatedChapterCount()).isEqualTo(2);

        ArgumentCaptor<Question> captor = ArgumentCaptor.forClass(Question.class);
        verify(questionRepository, org.mockito.Mockito.times(3)).save(captor.capture());
        List<Question> saved = captor.getAllValues();

        assertThat(saved.get(0).getImageUrl()).isNotBlank();
        assertThat(saved.get(0).getAnswers()).hasSize(3);
        assertThat(saved.get(0).getAnswers().get(0).getImageUrl()).isNull();
        assertThat(saved.get(0).getAnswers().get(1).getImageUrl()).isNotBlank();
        assertThat(saved.get(0).getAnswers().get(1).getIsCorrect()).isTrue();

        assertThat(saved.get(1).getImageUrl()).isNotBlank();
        assertThat(saved.get(1).getAnswers()).hasSize(2);

        assertThat(saved.get(2).getImageUrl()).isNull();
        assertThat(saved.get(2).getAnswers()).hasSize(2);
    }

    @Test
    void importQuestions_withMissingCorrectAnswer_shouldThrowAndNotSave() throws Exception {
        Path uploadDir = Files.createTempDirectory("exam-import-error-test");
        ReflectionTestUtils.setField(service, "uploadDir", uploadDir.toString());

        byte[] xlsx = buildInvalidWorkbook();
        MockMultipartFile file = new MockMultipartFile("file", "loi.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx);

        assertThatThrownBy(() -> service.importQuestions(file))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("lỗi");

        verify(questionRepository, never()).save(any());
    }

    private byte[] buildWorkbookWithEmbeddedImages() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet questionSheet = workbook.createSheet("Câu hỏi");
            Row q = questionSheet.createRow(1);
            q.createCell(0).setCellValue("C001");
            q.createCell(1).setCellValue("Toán 12");
            q.createCell(2).setCellValue("Chương 1");
            q.createCell(3).setCellValue("Ảnh này là gì?");

            Sheet answerSheet = workbook.createSheet("Đáp án");
            String[][] answers = {{"C001", "Hình tròn", "Đúng"}, {"C001", "Hình vuông", "Sai"}};
            for (int i = 0; i < answers.length; i++) {
                Row row = answerSheet.createRow(i + 1);
                row.createCell(0).setCellValue(answers[i][0]);
                row.createCell(1).setCellValue(answers[i][1]);
                row.createCell(2).setCellValue(answers[i][2]);
            }

            addImage(workbook, questionSheet, 1, 4);
            addImage(workbook, answerSheet, 1, 3);
            return toBytes(workbook);
        }
    }

    private byte[] buildInvalidWorkbook() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet questionSheet = workbook.createSheet("Câu hỏi");
            Row q = questionSheet.createRow(1);
            q.createCell(0).setCellValue("C001");
            q.createCell(1).setCellValue("Toán 12");
            q.createCell(2).setCellValue("Chương 1");
            q.createCell(3).setCellValue("Câu không có đáp án đúng?");

            Sheet answerSheet = workbook.createSheet("Đáp án");
            Row a1 = answerSheet.createRow(1);
            a1.createCell(0).setCellValue("C001");
            a1.createCell(1).setCellValue("Sai");
            a1.createCell(2).setCellValue("Sai");
            Row a2 = answerSheet.createRow(2);
            a2.createCell(0).setCellValue("C001");
            a2.createCell(1).setCellValue("Cũng sai");
            a2.createCell(2).setCellValue("Sai");
            return toBytes(workbook);
        }
    }

    private void addImage(XSSFWorkbook workbook, Sheet sheet, int rowIndex, int column) throws Exception {
        byte[] png = createPng();
        int pictureIndex = workbook.addPicture(png, XSSFWorkbook.PICTURE_TYPE_PNG);
        XSSFDrawing drawing = (XSSFDrawing) sheet.createDrawingPatriarch();
        XSSFClientAnchor anchor = new XSSFClientAnchor(0, 0, 0, 0, (short) column, rowIndex,
                (short) (column + 1), rowIndex + 1);
        drawing.createPicture(anchor, pictureIndex);
    }

    private byte[] createPng() throws Exception {
        BufferedImage image = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, 10, 10);
        graphics.setColor(Color.RED);
        graphics.fillOval(2, 2, 6, 6);
        graphics.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private byte[] toBytes(XSSFWorkbook workbook) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        workbook.write(out);
        return out.toByteArray();
    }
}
