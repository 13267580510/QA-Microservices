package org.example.backend.dto;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

public record AnswerDTO(
        Long id,
        String content,
        LocalDateTime createdTime,
        Integer likeCount,
        AuthorDTO author,
        List<String> answerImageUrls,
        List<CommentDTO> comments,
        Boolean userVoteStatus
) implements Serializable {}
