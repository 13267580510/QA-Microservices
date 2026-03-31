package org.example.qa.repository;

import org.example.qa.model.AnswerImage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AnswerImageRepository extends JpaRepository<AnswerImage, Long> {
    List<AnswerImage> findByAnswerId(Long answerId);
    void deleteAllByAnswerId(Long answerId);
}
