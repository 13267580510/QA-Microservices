package org.example.qa.repository;

import org.example.qa.model.AnswerReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AnswerReportRepository extends JpaRepository<AnswerReport, Long> {
    Page<AnswerReport> findAll(Pageable pageable);
}
