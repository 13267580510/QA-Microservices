package org.example.qa.repository;

import org.example.qa.model.QuestionContent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionContentRepository extends JpaRepository<QuestionContent, Long> {
    QuestionContent findByQuestionId(Long questionId);
    void deleteByQuestionId(Long questionId);
}
