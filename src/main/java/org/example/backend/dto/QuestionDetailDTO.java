package org.example.backend.dto;
//
//import org.example.backend.dto.AnswerDTO;
//import org.example.backend.dto.AuthorDTO;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

public record QuestionDetailDTO(
        Long id,
        String title,
        String content,
        LocalDateTime createdTime,
        LocalDateTime updatedTime,
        int viewCount,
        long categoryId,
        AuthorDTO author,
        List<AnswerDTO> answers,
        int likeCount,
        int dislikeCount,
        Boolean userVoteStatus,
        Long solvedAnswerId,
        boolean isCollected
) implements Serializable {}