package com.gr1.exam.module.grading.service;

import com.gr1.exam.core.exception.ForbiddenException;
import com.gr1.exam.core.exception.ResourceNotFoundException;
import com.gr1.exam.module.exam.entity.ExamVariantQuestion;
import com.gr1.exam.module.exam.entity.ExamVariantAnswer;
import com.gr1.exam.module.exam.repository.ExamVariantQuestionRepository;
import com.gr1.exam.module.exam.repository.ExamVariantAnswerRepository;
import com.gr1.exam.module.grading.dto.ExamResultsResponseDTO;
import com.gr1.exam.module.grading.dto.ResultResponseDTO;
import com.gr1.exam.module.grading.entity.Result;
import com.gr1.exam.module.grading.repository.ResultRepository;
import com.gr1.exam.module.question.entity.Answer;
import com.gr1.exam.module.question.repository.AnswerRepository;
import com.gr1.exam.module.session.entity.ExamSession;
import com.gr1.exam.module.session.entity.UserAnswer;
import com.gr1.exam.module.session.entity.UserAnswerSelection;
import com.gr1.exam.module.session.repository.ExamSessionRepository;
import com.gr1.exam.module.session.repository.UserAnswerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service chấm điểm tự động và thống kê kết quả.
 */
@Service
@RequiredArgsConstructor
public class GradingService {

    private final ResultRepository resultRepository;
    private final UserAnswerRepository userAnswerRepository;
    private final ExamSessionRepository examSessionRepository;
    private final ExamVariantQuestionRepository examVariantQuestionRepository;
    private final ExamVariantAnswerRepository examVariantAnswerRepository;

    @Transactional
    public ResultResponseDTO grade(Integer examSessionId) {
        ExamSession examSession = examSessionRepository.findById(examSessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Phiên thi không tìm thấy với id: " + examSessionId));

        Result existing = resultRepository.findByExamSessionId(examSessionId).orElse(null);

        // Lấy variant questions từ variant đã gán
        List<ExamVariantQuestion> variantQuestions = examVariantQuestionRepository
                .findByVariantIdOrderByOrderIndex(examSession.getVariant().getId());
        int totalQuestions = variantQuestions.size();

        // ★ Chấm điểm dựa trên SNAPSHOT đáp án đúng (chống sửa ngân hàng câu hỏi khi đang thi).
        // Fallback về Answer.isCorrect live cho dữ liệu cũ chưa backfill snapshot.
        Map<Integer, Set<Integer>> correctAnswerIdsByQuestionId = loadCorrectAnswerIdsByQuestion(variantQuestions);
        // Load đáp án user đã chọn
        Map<Integer, Set<Integer>> selectedAnswerIdsByVarQuestion = loadSelectedAnswerIdsByVarQuestion(examSessionId);

        int totalCorrect = 0;
        for (ExamVariantQuestion vq : variantQuestions) {
            Set<Integer> correctSet = correctAnswerIdsByQuestionId.getOrDefault(vq.getId(), Set.of());
            Set<Integer> selectedSet = selectedAnswerIdsByVarQuestion.getOrDefault(vq.getId(), Set.of());
            if (correctSet.equals(selectedSet)) {
                totalCorrect++;
            }
        }

        float score = totalQuestions == 0 ? 0.0f : ((float) totalCorrect / (float) totalQuestions) * 10.0f;

        Result result = existing == null
                ? Result.builder().examSession(examSession).build()
                : existing;

        result.setScore(score);
        result.setTotalCorrect(totalCorrect);
        result.setSubmittedAt(LocalDateTime.now());

        result = resultRepository.save(result);
        return toResultResponseDTO(result, totalQuestions, null);
    }

    /**
     * Kết quả của 1 phiên thi.
     *
     * <p>Phân quyền: ADMIN/TEACHER xem được mọi phiên; STUDENT chỉ xem được phiên
     * của chính mình — tránh việc thí sinh đoán {@code sessionId} để xem điểm của nhau.
     */
    @Transactional(readOnly = true)
    public ResultResponseDTO getResultBySession(Integer sessionId, Integer requesterUserId, boolean requesterIsStaff) {
        Result result = resultRepository.findByExamSessionId(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Kết quả không tìm thấy cho sessionId: " + sessionId));

        if (!requesterIsStaff) {
            Integer ownerId = result.getExamSession().getUser().getId();
            if (!ownerId.equals(requesterUserId)) {
                throw new ForbiddenException("Bạn không có quyền xem kết quả của phiên thi này.");
            }
        }

        int totalQuestions = result.getExamSession().getExam().getTotalQuestions();
        return toResultResponseDTO(result, totalQuestions, null);
    }

    @Transactional(readOnly = true)
    public List<ResultResponseDTO> getMyResults(Integer userId) {
        List<Result> results = resultRepository.findByExamSessionUserId(userId);
        return results.stream()
                .sorted(Comparator.comparing((Result r) -> r.getSubmittedAt() == null ? LocalDateTime.MIN : r.getSubmittedAt())
                        .reversed())
                .map(result -> toResultResponseDTO(result, result.getExamSession().getExam().getTotalQuestions(), null))
                .toList();
    }

    @Transactional(readOnly = true)
    public ExamResultsResponseDTO getResultsByExam(Integer examId) {
        List<Result> results = resultRepository.findByExamSessionExamId(examId);

        if (results.isEmpty()) {
            ExamSession anySession = examSessionRepository.findByExamId(examId).stream().findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Kỳ thi không tìm thấy với id: " + examId));
            return ExamResultsResponseDTO.builder()
                    .examId(examId)
                    .examTitle(anySession.getExam().getTitle())
                    .statistics(emptyStats())
                    .results(new ArrayList<>())
                    .build();
        }

        List<Result> sorted = results.stream()
                .sorted(Comparator.comparing(Result::getScore, Comparator.nullsFirst(Comparator.reverseOrder()))
                        .thenComparing(Result::getSubmittedAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        List<ResultResponseDTO> responseResults = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            Result result = sorted.get(i);
            responseResults.add(toResultResponseDTO(result, result.getExamSession().getExam().getTotalQuestions(), i + 1));
        }

        float average = (float) sorted.stream().mapToDouble(r -> r.getScore() == null ? 0.0 : r.getScore()).average()
                .orElse(0.0);
        float highest = (float) sorted.stream().mapToDouble(r -> r.getScore() == null ? 0.0 : r.getScore()).max().orElse(0.0);
        float lowest = (float) sorted.stream().mapToDouble(r -> r.getScore() == null ? 0.0 : r.getScore()).min().orElse(0.0);

        ExamResultsResponseDTO.ScoreDistributionDTO distribution = buildDistribution(sorted);

        return ExamResultsResponseDTO.builder()
                .examId(examId)
                .examTitle(sorted.getFirst().getExamSession().getExam().getTitle())
                .statistics(ExamResultsResponseDTO.StatisticsDTO.builder()
                        .average(average)
                        .highest(highest)
                        .lowest(lowest)
                        .totalSubmitted(sorted.size())
                        .distribution(distribution)
                        .build())
                .results(responseResults)
                .build();
    }

    /**
     * Load đáp án đúng theo từng câu hỏi variant, ưu tiên snapshot.
     *
     * <p>Key = {@code exam_variant_questions.id}. Value = tập ID đáp án (theo {@code answers.id})
     * được đánh dấu đúng tại thời điểm sinh đề.
     *
     * <p>Nếu {@code is_correct_snapshot} NULL (dữ liệu cũ chưa backfill) → fallback về
     * {@code Answer.isCorrect} live.
     */
    private Map<Integer, Set<Integer>> loadCorrectAnswerIdsByQuestion(List<ExamVariantQuestion> variantQuestions) {
        Map<Integer, Set<Integer>> correctByVariantQuestion = new HashMap<>();
        if (variantQuestions.isEmpty()) {
            return correctByVariantQuestion;
        }

        // 1 query cho cả đề thay vì 1 query mỗi câu.
        Map<Integer, List<ExamVariantAnswer>> answersByQuestionId = examVariantAnswerRepository
                .findWithAnswerByVariantQuestionIds(
                        variantQuestions.stream().map(ExamVariantQuestion::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(va -> va.getVariantQuestion().getId()));

        for (ExamVariantQuestion vq : variantQuestions) {
            Set<Integer> correctIds = new HashSet<>();
            for (ExamVariantAnswer va : answersByQuestionId.getOrDefault(vq.getId(), List.of())) {
                // Dữ liệu cũ chưa backfill (content_snapshot NULL) → fallback về entity live.
                // Đáp án đã bị soft-delete sẽ không resolve được proxy → coi như không đúng.
                boolean legacy = va.getContentSnapshot() == null;
                Boolean isCorrect = legacy ? safeLiveIsCorrect(va) : va.getIsCorrectSnapshot();
                if (Boolean.TRUE.equals(isCorrect) && va.getAnswer() != null) {
                    correctIds.add(va.getAnswer().getId());
                }
            }
            correctByVariantQuestion.put(vq.getId(), correctIds);
        }
        return correctByVariantQuestion;
    }

    /**
     * Đọc {@code isCorrect} live của đáp án — trả về {@code null} nếu đáp án đã bị soft-delete.
     */
    private Boolean safeLiveIsCorrect(ExamVariantAnswer va) {
        try {
            return va.getAnswer() == null ? null : va.getAnswer().getIsCorrect();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private Map<Integer, Set<Integer>> loadSelectedAnswerIdsByVarQuestion(Integer examSessionId) {
        List<UserAnswer> userAnswers = userAnswerRepository.findByExamSessionIdWithSelections(examSessionId);
        Map<Integer, Set<Integer>> selectedByVarQuestion = new HashMap<>();
        for (UserAnswer userAnswer : userAnswers) {
            Set<Integer> selectedIds = userAnswer.getSelectedAnswers().stream()
                    .map(selection -> safeSelectedAnswerId(selection))
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            selectedByVarQuestion.put(userAnswer.getVariantQuestion().getId(), selectedIds);
        }
        return selectedByVarQuestion;
    }

    /**
     * Đọc ID đáp án đã chọn — trả về {@code null} nếu đáp án đã bị soft-delete.
     */
    private Integer safeSelectedAnswerId(UserAnswerSelection selection) {
        try {
            return selection.getSelectedAnswer() == null ? null : selection.getSelectedAnswer().getId();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private ResultResponseDTO toResultResponseDTO(Result result, Integer totalQuestions, Integer rank) {
        return ResultResponseDTO.builder()
                .id(result.getId())
                .rank(rank)
                .examSessionId(result.getExamSession().getId())
                .examTitle(result.getExamSession().getExam().getTitle())
                .studentName(result.getExamSession().getUser().getName())
                .score(result.getScore())
                .totalCorrect(result.getTotalCorrect())
                .totalQuestions(totalQuestions)
                .submittedAt(result.getSubmittedAt())
                .build();
    }

    private ExamResultsResponseDTO.StatisticsDTO emptyStats() {
        return ExamResultsResponseDTO.StatisticsDTO.builder()
                .average(0.0f)
                .highest(0.0f)
                .lowest(0.0f)
                .totalSubmitted(0)
                .distribution(ExamResultsResponseDTO.ScoreDistributionDTO.builder()
                        .from0To2(0)
                        .from2To4(0)
                        .from4To6(0)
                        .from6To8(0)
                        .from8To10(0)
                        .build())
                .build();
    }

    private ExamResultsResponseDTO.ScoreDistributionDTO buildDistribution(List<Result> results) {
        int from0To2 = 0, from2To4 = 0, from4To6 = 0, from6To8 = 0, from8To10 = 0;

        for (Result result : results) {
            float score = result.getScore() == null ? 0.0f : result.getScore();
            if (score < 2.0f) from0To2++;
            else if (score < 4.0f) from2To4++;
            else if (score < 6.0f) from4To6++;
            else if (score < 8.0f) from6To8++;
            else from8To10++;
        }

        return ExamResultsResponseDTO.ScoreDistributionDTO.builder()
                .from0To2(from0To2).from2To4(from2To4).from4To6(from4To6)
                .from6To8(from6To8).from8To10(from8To10)
                .build();
    }
}
