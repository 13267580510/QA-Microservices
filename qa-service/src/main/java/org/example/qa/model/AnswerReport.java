package org.example.qa.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "answer_reports")
public class AnswerReport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private Long answerId;
    private Long reporterId;
    private String reason;
    private LocalDateTime reportedAt;
    
    @PrePersist
    protected void onCreate() {
        reportedAt = LocalDateTime.now();
    }
}
