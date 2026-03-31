package org.example.qa.repository;

import org.example.qa.model.QuestionImage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface QuestionImageRepository extends JpaRepository<QuestionImage, Long> {
    List<QuestionImage> findByQuestionId(Long questionId);
    void deleteAllByQuestionId(Long questionId);
}
