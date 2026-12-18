package com.gr1.exam.module.exam.repository;

import com.gr1.exam.module.exam.entity.ExamVariant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExamVariantRepository extends JpaRepository<ExamVariant, Integer> {
    List<ExamVariant> findByExamId(Integer examId);
    long countByExamId(Integer examId);

    /**
     * Chọn ngẫu nhiên 1 đề đã tráo sẵn của kỳ thi ngay ở DB.
     * Tránh phải load toàn bộ variant (N đề) chỉ để lấy một cái.
     */
    @Query(value = "SELECT * FROM exam_variants WHERE exam_id = :examId ORDER BY RAND() LIMIT 1",
            nativeQuery = true)
    Optional<ExamVariant> findRandomByExamId(@Param("examId") Integer examId);
}
