package org.example.ai.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import jakarta.persistence.*;
import java.time.LocalDateTime;

import lombok.Builder;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "chat_sessions")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatSessionEntity {

    @Id
    @Column(name = "session_id", length = 64)
    private String sessionId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "title")
    private String title = "新对话";

    @Column(name = "created_at")
    @CreationTimestamp
    private LocalDateTime createdAt;

    @Column(name = "last_accessed")
    @UpdateTimestamp
    private LocalDateTime lastAccessed;

    @Column(name = "message_count")
    private Integer messageCount = 0;

    @Column(name = "is_active")
    private Boolean isActive = true;

    @Column(name = "expiry_time")
    private LocalDateTime expiryTime;
}