package com.gr1.exam.module.question.repository;

import com.gr1.exam.module.question.entity.Chapter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChapterRepository extends JpaRepository<Chapter, Integer> {
    List<Chapter> findBySubjectIdOrderByIdAsc(Integer subjectId);
    long countBySubjectId(Integer subjectId);

    java.util.Optional<Chapter> findFirstByDeletedFalseAndSubjectIdAndNameIgnoreCase(
            Integer subjectId, String name);
}
