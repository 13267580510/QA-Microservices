package org.example.backend.converter;

import org.example.backend.dto.*;
import org.example.backend.model.*;
import org.example.backend.repository.*;
import org.example.backend.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 问题相关对象转换器：专门负责 Entity -> DTO 的转换
 * 解耦 DTO 和 Repository/Service 的直接依赖
 */
@Component
public class QuestionConverter {
    private static final String DEFAULT_AVATAR_PATH = "/uploads/avatars/default_avat.svg";

    // 注入所需依赖
    @Autowired
    private QuestionVoteRepository questionVoteRepository;
    @Autowired
    private UserService userService;
    @Autowired
    private QuestionImageRepository questionImageRepository;
    @Autowired
    private AnswerImageRepository answerImageRepository;
    @Autowired
    private AnswerCommentRepository answerCommentRepository;
    @Autowired
    private AnswerVoteRepository answerVoteRepository;
    @Autowired
    private QuestionCollectRepository questionCollectRepository;

    /**
     * Question -> QuestionDetailDTO
     */
    public QuestionDetailDTO convertToDetailDTO(Question question, Long userId) {
        // 1. 获取当前用户
        User currentUser = userId != null ? userService.findUserById(userId) : null;

        // 2. 转换回答列表
        List<AnswerDTO> answerDTOS = question.getAnswers().stream()
                .map(answer -> convertToAnswerDTO(answer, currentUser))
                .collect(Collectors.toList());

        // 3. 问题投票状态
        Boolean userVoteStatus = getQuestionVoteStatus(question, currentUser);

        // 4. 收藏状态
        boolean isCollected = getQuestionCollectStatus(question, currentUser);

        // 5. 解决答案ID
        Long solvedAnswerId = question.getIsSolved() != null ? question.getIsSolved().getId() : null;

        // 6. 内容获取
        String content = question.getContent() != null ? question.getContent().getContent() : "";

        return new QuestionDetailDTO(
                question.getId(),
                question.getTitle(),
                content,
                question.getCreatedTime(),
                question.getUpdatedTime(),
                question.getViewCount(),
                question.getCategoryId(),
                convertToAuthorDTO(question.getAuthor()),
                answerDTOS,
                question.getLikeCount(),
                question.getDislikeCount(),
                userVoteStatus,
                solvedAnswerId,
                isCollected
        );
    }

    /**
     * Answer -> AnswerDTO
     */
    public AnswerDTO convertToAnswerDTO(Answer answer, User currentUser) {
        // 1. 回答图片
        List<String> answerImageUrls = answerImageRepository.findByAnswerId(answer.getId()).stream()
                .map(AnswerImage::getImagePath)
                .collect(Collectors.toList());

        // 2. 评论列表
        List<CommentDTO> commentDTOS = getAnswerComments(answer);

        // 3. 回答点赞数
        Integer likeCount = answerVoteRepository.countByAnswerIdAndVoteType(answer.getId(), true);
        likeCount = likeCount == null ? 0 : likeCount;

        // 4. 用户对回答的投票状态
        Boolean userVoteStatus = getAnswerVoteStatus(answer, currentUser);

        return new AnswerDTO(
                answer.getId(),
                answer.getContent(),
                answer.getCreatedTime(),
                likeCount,
                convertToAuthorDTO(answer.getAuthor()),
                answerImageUrls,
                commentDTOS,
                userVoteStatus
        );
    }

    /**
     * Comment -> CommentDTO
     */
    public CommentDTO convertToCommentDTO(AnswerComment comment) {
        // 作者信息
        AuthorDTO author = userService.findByIdReOPU(comment.getUserId())
                .map(this::convertToAuthorDTO)
                .orElse(null);

        // 子评论
        List<CommentDTO> childComments = answerCommentRepository.findByParentCommentId(comment.getId()).stream()
                .map(this::convertToCommentDTO)
                .collect(Collectors.toList());

        return new CommentDTO(
                comment.getId(),
                comment.getContent(),
                comment.getCreatedAt(),
                author,
                childComments
        );
    }

    /**
     * User -> AuthorDTO
     */
    public AuthorDTO convertToAuthorDTO(User user) {
        String avatar = Optional.ofNullable(user.getUserAvatar())
                .map(UserAvatar::getAvatarPath)
                .orElse(DEFAULT_AVATAR_PATH);

        return new AuthorDTO(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                avatar
        );
    }

    // ========== 私有辅助方法 ==========
    /**
     * 获取问题投票状态
     */
    private Boolean getQuestionVoteStatus(Question question, User currentUser) {
        if (currentUser == null) {
            return null;
        }
        Optional<QuestionVote> vote = questionVoteRepository.findByUserIdAndQuestionId(currentUser.getId(), question.getId());
        return vote.map(QuestionVote::getVoteType).orElse(null);
    }

    /**
     * 获取问题收藏状态
     */
    private boolean getQuestionCollectStatus(Question question, User currentUser) {
        if (currentUser == null) {
            return false;
        }
        return questionCollectRepository.existsByUserIdAndQuestionId(currentUser.getId(), question.getId());
    }

    /**
     * 获取回答投票状态
     */
    private Boolean getAnswerVoteStatus(Answer answer, User currentUser) {
        if (currentUser == null) {
            return null;
        }
        Optional<AnswerVote> vote = answerVoteRepository.findByUserIdAndAnswerId(currentUser.getId(), answer.getId());
        return vote.map(AnswerVote::getVoteType).orElse(null);
    }

    /**
     * 获取回答的一级评论
     */
    private List<CommentDTO> getAnswerComments(Answer answer) {
        List<AnswerComment> comments = answerCommentRepository.findByAnswerIdAndParentCommentIdIsNull(answer.getId());
        return comments.stream()
                .map(this::convertToCommentDTO)
                .collect(Collectors.toList());
    }
}