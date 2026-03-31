package org.example.qa.dto;



import org.example.qa.converter.QuestionConverter;
import org.example.qa.model.Question;
import org.example.qa.model.User;
import org.example.qa.dto.AuthorDTO;
import org.example.qa.service.UserClientService;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public record AdminQuestionListDTO(
        Long id,
        String title,
        QuestionContentDTO content,
        AuthorDTO author,
        LocalDateTime createdTime,
        LocalDateTime updatedTime,
        int viewCount,
        String status,
        Long categoryId,
        Integer reportCount,
        Integer likeCount,
        Integer dislikeCount
)implements Serializable {
    public static AdminQuestionListDTO fromQuestion(Question question,AuthorDTO author) {
        return new AdminQuestionListDTO(
                question.getId(),
                question.getTitle(),
                new QuestionContentDTO(
                        question.getContent().getId(),
                        question.getContent().getContent()
                ),
                new AuthorDTO(
                        author.id(),
                        author.nickname(),
                        author.avatar()
                ),
                question.getCreatedTime(),
                question.getUpdatedTime(),
                question.getViewCount(),
                question.getStatus().toString(),
                question.getCategoryId(),
                question.getReportCount(),
                question.getLikeCount(),
                question.getDislikeCount()
        );
    }



    public record QuestionContentDTO(Long id, String content) {}


    public record AuthorityDTO(String authority) {}
}