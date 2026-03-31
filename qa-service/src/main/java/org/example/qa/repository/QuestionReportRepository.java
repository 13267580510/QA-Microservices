package org.example.qa.repository;

import org.example.qa.model.QuestionReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.example.qa.model.ReportStatus;
import java.time.LocalDateTime;
import java.util.Collection;

@Repository
public interface QuestionReportRepository extends JpaRepository<QuestionReport, Long> {
    Page<QuestionReport> findAll(Pageable pageable);
    
    boolean existsByQuestionIdAndReporterIdAndStatus(Long questionId, Long reporterId, ReportStatus status);



    @Query("SELECT qr FROM QuestionReport qr " +
            "WHERE (:status IS NULL OR qr.status = :status) AND " +
            "(:startTime IS NULL OR qr.reportTime >= :startTime) AND " +
            "(:endTime IS NULL OR qr.reportTime <= :endTime) AND " +
            "(:questionId IS NULL OR qr.question.id = :questionId) AND " +
            "(:reporterId IS NULL OR qr.reporter.id = :reporterId)")
    Page<QuestionReport> findQuestionReports(
            @Param("status") ReportStatus status,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("questionId") Long questionId,
            @Param("reporterId") Long reporterId,
            Pageable pageable
    );
}
