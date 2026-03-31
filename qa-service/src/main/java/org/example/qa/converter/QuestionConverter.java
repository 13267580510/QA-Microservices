package org.example.qa.converter;

import org.example.qa.dto.UserInfoDTO;
import cn.hutool.system.UserInfo;
import org.example.qa.dto.*;
import org.example.qa.model.*;
import org.example.qa.repository.*;
import org.example.qa.service.UserClientService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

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
    private QuestionImageRepository questionImageRepository;
    @Autowired
    private AnswerImageRepository answerImageRepository;
    @Autowired
    private AnswerCommentRepository answerCommentRepository;
    @Autowired
    private AnswerVoteRepository answerVoteRepository;
    @Autowired
    private QuestionCollectRepository questionCollectRepository;
    @Autowired
    private  UserClientService userClientService;
    /**
     * Question -> QuestionDetailDTO
     */
    public QuestionDetailDTO convertToDetailDTO(Question question, Long userId) {
        // 1. 获取当前用户（使用 Optional 处理可能不存在的用户）
        Optional<UserInfoDTO> currentUserOpt = Optional.ofNullable(userId)
                .flatMap(userClientService::findById);
        UserInfoDTO currentUser = currentUserOpt.orElse(null);
        AuthorDTO authorDTO = new AuthorDTO(currentUser.getId(), currentUser.getNickname(),currentUser.getAvatar());

        // 2. 转换回答列表（传递 Optional，避免传递 null）
        List<AnswerDTO> answerDTOS = question.getAnswers().stream()
                .map(answer -> convertToAnswerDTO(answer, currentUserOpt))
                .collect(Collectors.toList());

        // 3. 问题投票状态
        Boolean userVoteStatus = getQuestionVoteStatus(question, currentUserOpt);

        // 4. 收藏状态
        boolean isCollected = getQuestionCollectStatus(question, currentUserOpt);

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
                authorDTO,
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
    public AnswerDTO convertToAnswerDTO(Answer answer, Optional<UserInfoDTO> currentUserOpt) {
        // 1. 回答图片
        List<String> answerImageUrls = answerImageRepository.findByAnswerId(answer.getId()).stream()
                .map(AnswerImage::getImageUrl)
                .collect(Collectors.toList());

        UserInfoDTO currentUser = currentUserOpt.orElse(null);
        AuthorDTO authorDTO = new AuthorDTO(currentUser.getId(), currentUser.getNickname(),currentUser.getAvatar());


        // 2. 评论列表
        List<CommentDTO> commentDTOS = getAnswerComments(answer);

        // 3. 回答点赞数
        Integer likeCount = answerVoteRepository.countByAnswerIdAndVoteType(answer.getId(), true);
        likeCount = likeCount == null ? 0 : likeCount;

        // 4. 用户对回答的投票状态
        Boolean userVoteStatus = getAnswerVoteStatus(answer, currentUserOpt);

        return new AnswerDTO(
                answer.getId(),
                answer.getContent(),
                answer.getCreatedTime(),
                likeCount,
                authorDTO,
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
        AuthorDTO author = userClientService.findById(comment.getUserId())
                .map(this::convertUserInfoDtoToAuthorDTO)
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
                user.getNickname(),
                avatar
        );
    }

    public User toEntity(UserInfoDTO dto) {
        if (dto == null) {
            return null;
        }

        User user = new User();

        // 基础字段映射
        user.setId(dto.getId());
        user.setUsername(dto.getUsername());
        user.setPassword(dto.getPassword());
        user.setNickname(dto.getNickname());
        user.setEmail(dto.getEmail());
        user.setStatus(dto.getStatus());
        user.setIntroduction(dto.getIntroduction());
        user.setAge(dto.getAge());
        user.setResidence(dto.getResidence());

        // 处理枚举类型
        if (StringUtils.hasText(dto.getRole())) {
            try {
                user.setRole(User.UserRole.valueOf(dto.getRole().toUpperCase()));
            } catch (IllegalArgumentException e) {
                // 如果角色值无效，默认为 USER
                user.setRole(User.UserRole.USER);
            }
        }

        if (StringUtils.hasText(dto.getSex())) {
            try {
                user.setSex(User.Gender.valueOf(dto.getSex().toUpperCase()));
            } catch (IllegalArgumentException e) {
                // 性别无效时保持为 null
                user.setSex(null);
            }
        }

        // 处理头像
        if (StringUtils.hasText(dto.getAvatar())) {
            UserAvatar avatar = new UserAvatar();
            avatar.setAvatarPath(dto.getAvatar());
            avatar.setUser(user);
            user.setUserAvatar(avatar);
        }

        return user;
    }

    /**
     * UserInfoDto -> AuthorDTO
     */
    public AuthorDTO convertUserInfoDtoToAuthorDTO(UserInfoDTO user) {
        if(user.getAvatar()==null) {
            user.setAvatar(DEFAULT_AVATAR_PATH);
        }

        return new AuthorDTO(
                user.getId(),
                user.getNickname(),
                user.getAvatar()
        );
    }



    // ========== 私有辅助方法 ==========
    /**
     * 获取问题投票状态
     */
    private Boolean getQuestionVoteStatus(Question question, Optional<UserInfoDTO> currentUser) {
        if (currentUser == null) {
            return null;
        }
        Optional<QuestionVote> vote = questionVoteRepository.findByUserIdAndQuestionId(currentUser.get().getId(), question.getId());
        return vote.map(QuestionVote::getVoteType).orElse(null);
    }

    /**
     * 获取问题收藏状态
     */
    private boolean getQuestionCollectStatus(Question question, Optional<UserInfoDTO> currentUser) {
        if (currentUser == null) {
            return false;
        }
        return questionCollectRepository.existsByUserIdAndQuestionId(currentUser.get().getId(), question.getId());
    }

    /**
     * 获取回答投票状态
     */
    private Boolean getAnswerVoteStatus(Answer answer, Optional<UserInfoDTO> currentUserOpt) {
        return currentUserOpt
                .flatMap(user -> answerVoteRepository.findByUserIdAndAnswerId(user.getId(), answer.getId()))
                .map(vote -> {
                    Boolean voteType = vote.getVoteType();
                    // 假设 voteType: 1 = 点赞, 0 = 点踩
                   return voteType;
                })
                .orElse(null);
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