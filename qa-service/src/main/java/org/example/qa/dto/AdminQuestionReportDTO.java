package org.example.qa.dto;


import org.example.qa.model.QuestionReport;
import org.example.qa.model.ReasonStatus;
import org.example.qa.model.ReportStatus;
import org.example.qa.model.User;
import org.example.qa.service.UserClientService;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Optional;

public  record AdminQuestionReportDTO(
        Long id,
        Long questionId,
        Long authorId,
        Long reporterId,
        String reporterUsername,
        String questionTitle,
        String questionContent,
        ReasonStatus reason,
        String description,
        LocalDateTime reportTime,
        ReportStatus status
)implements Serializable {

    public static AdminQuestionReportDTO fromQuestionReport(QuestionReport report) {

        return new AdminQuestionReportDTO(
                report.getId(),
                report.getQuestion().getId(),
                report.getQuestion().getUserId(),
                report.getReporter().getId(),
                report.getReporter().getUsername(),
                report.getQuestion().getTitle(),
                report.getQuestion().getContent().getContent(),
                report.getReason(),
                report.getDescription(),
                report.getReportTime(),
                report.getStatus()
        );
    }
}