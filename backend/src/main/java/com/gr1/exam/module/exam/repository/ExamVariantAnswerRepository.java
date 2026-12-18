package com.gr1.exam.module.exam.repository;

import com.gr1.exam.module.exam.entity.ExamVariantAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ExamVariantAnswerRepository extends JpaRepository<ExamVariantAnswer, Integer> {
    List<ExamVariantAnswer> findByVariantQuestionIdOrderByOrderIndex(Integer variantQuestionId);
    List<ExamVariantAnswer> findByIdIn(List<Integer> ids);

    /**
     * Load đáp án của nhiều câu trong 1 query kèm đáp án gốc đã fetch sẵn.
     * Tránh N+1 khi mở đề thi hoặc chấm điểm cả đề.
     */
    @Query("SELECT va FROM ExamVariantAnswer va "
            + "JOIN FETCH va.answer "
            + "JOIN FETCH va.variantQuestion "
            + "WHERE va.variantQuestion.id IN :variantQuestionIds "
            + "ORDER BY va.variantQuestion.id, va.orderIndex")
    List<ExamVariantAnswer> findWithAnswerByVariantQuestionIds(
            @Param("variantQuestionIds") Collection<Integer> variantQuestionIds);
}
