package org.example.qa.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "question_content")
@Data
public class QuestionContent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id")
    @JsonIgnore
    private Question question;
    
    @Column(name = "content", columnDefinition = "TEXT")
    private String content;
    
    @Column(name = "content_type")
    private String contentType = "MARKDOWN"; // MARKDOWN, HTML, PLAIN_TEXT
}