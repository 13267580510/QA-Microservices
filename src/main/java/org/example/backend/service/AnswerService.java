//answerservice.java
package org.example.backend.service;

import org.example.backend.dto.UserReplyDTO;
import org.example.backend.model.*;
import org.example.backend.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class AnswerService {
    @Autowired
    private AnswerRepository answerRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AnswerReportRepository answerReportRepository;

    @Autowired
    private AnswerCommentRepository answerCommentRepository;

    @Autowired
    private ImageUploadService imageUploadService;

    @Autowired
    private AnswerImageService answerImageService;

    // 新增的回答投票仓库也改为自动注入
    @Autowired
    private AnswerVoteRepository answerVoteRepository;
    @Transactional
    @CacheEvict(value = "questions", key = "#a0") // 直接取 questionId
    public Answer createAnswer(Long questionId, Long userId, LocalDateTime answerTime, String content) throws IOException {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new RuntimeException("问题不存在"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));


        Answer answer = new Answer();
        answer.setQuestion(question);
        answer.setAuthor(user);
        answer.setCreatedTime(answerTime);

        // 正则表达式：匹配 src 属性值中的 "temp_" 字符串（不区分大小写）
        Pattern pattern1 = Pattern.compile("src=['\"](.*?temp_)(.*?)['\"]", Pattern.CASE_INSENSITIVE);
        Matcher matcher1 = pattern1.matcher(content);

        // 构建替换后的内容
        StringBuffer result = new StringBuffer();
        while (matcher1.find()) {
            // 提取匹配到的分组：group(1) 是 "temp_" 前的路径，group(2) 是剩余部分
            String tempPart = matcher1.group(1); // 例如："http://127.0.0.1:8080/uploads/"
            String restPart = matcher1.group(2); // 例如："4f38eb1e-d103-4382-9903-55dacb3967db_100 (3).png"

            // 删除 "temp_" 部分
            String newPath = tempPart.replace("temp_", "") + restPart;

            // 替换到原内容中
            matcher1.appendReplacement(result, "src='" + newPath + "'");
        }
        matcher1.appendTail(result);
        answer.setContent(String.valueOf(result));

        Answer answerRes=  answerRepository.save(answer);
        // 提取content中所有img标签的src属性
        Pattern pattern2 = Pattern.compile("<img[^>]+src\\s*=\\s*['\"]([^'\"]+)['\"][^>]*>");
        Matcher matcher2 = pattern2.matcher(content);
        while (matcher2.find()) {
            String imgUrl = matcher2.group(1);
            // 获取图片名称
            String imageName = imgUrl.substring(imgUrl.lastIndexOf('/') + 1);
            imgUrl = imageUploadService.saveImage("uploads/temp_answer",imageName,"uploads/answer");
            // 创建QuestionImage对象并保存到数据库
            answerImageService.saveImage(answerRes.getId(),imgUrl);
        }

        return answerRes;
    }


    public boolean deleteReply(Long replyId, Long currentUserId) {
        // 先尝试删除回答
        Answer answer = answerRepository.findById(replyId).orElse(null);
        if (answer != null) {
            if (answer.getAuthor().getId().equals(currentUserId)) {
                answerRepository.delete(answer);
                return true;
            } else {
                return false;
            }
        }

        // 如果不是回答，尝试删除评论
        AnswerComment comment = answerCommentRepository.findById(replyId).orElse(null);
        if (comment != null) {
            if (comment.getUserId().equals(currentUserId)) {
                answerCommentRepository.delete(comment);
                return true;
            } else {
                return false;
            }
        }

        return false;
    }



    public String getAnswerContentById(Long answerId) {
        // 这里假设 Answer 类有一个 content 字段存储回答内容
        return answerRepository.findById(answerId)
                .map(Answer::getContent)
                .orElse(null);
    }


    // ========== 新增：回答点赞/点踩核心方法（改造自问题投票逻辑） ==========
    /**
     * 回答点赞/点踩核心方法
     * @param answerId 回答ID
     * @param voteType 投票类型：true=点赞，false=点踩
     * @param username 用户名
     * @return 操作结果提示信息
     */
    @Transactional
    public String voteAnswer(Long answerId, Boolean voteType, String username) {
        // 1. 查找回答，不存在则抛异常
        Answer answer = findAnswerById(answerId);
        // 2. 查找用户，不存在则抛异常
        User user = findUserByUsername(username);

        // 3. 记录投票操作日志
        logVoteAction(username);

        // 4. 检查用户是否已对该回答投票
        Optional<AnswerVote> existingVote = answerVoteRepository.findByUserIdAndAnswerId(user.getId(), answerId);

        if (existingVote.isPresent()) {
            // 已有投票：处理取消/切换投票
            return handleExistingVote(existingVote.get(), voteType);
        } else {
            // 无投票：创建新投票记录
            return createNewVote(answer, user, voteType);
        }
    }

    /**
     * 根据回答ID查找回答
     * @param answerId 回答ID
     * @return 回答对象
     * @throws RuntimeException 回答不存在时抛出
     */
    private Answer findAnswerById(Long answerId) {
        return answerRepository.findById(answerId)
                .orElseThrow(() -> new RuntimeException("回答不存在"));
    }

    /**
     * 根据用户名查找用户（复用逻辑，适配你的User模型）
     * @param username 用户名
     * @return 用户对象
     * @throws RuntimeException 用户不存在时抛出
     */
    private User findUserByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
    }

    /**
     * 记录投票操作日志
     * @param username 用户名
     */
    private void logVoteAction(String username) {
        System.out.println("当前用户 : " + username + " 执行回答的点赞或点踩功能");
    }

    /**
     * 处理已有投票的情况（取消/切换投票）
     * @param existingVote 已有投票记录
     * @param voteType 新投票类型
     * @return 操作结果提示
     */
    private String handleExistingVote(AnswerVote existingVote, Boolean voteType) {
        System.out.println("执行回答投票的取消/切换操作");
        if (existingVote.getVoteType().equals(voteType)) {
            // 相同投票类型：取消投票
            answerVoteRepository.delete(existingVote);
            return getCancelVoteMessage(voteType);
        } else {
            // 不同投票类型：切换投票
            existingVote.setVoteType(voteType);
            answerVoteRepository.save(existingVote);
            return getVoteSuccessMessage(voteType);
        }
    }

    /**
     * 获取取消投票的提示信息
     * @param voteType 投票类型
     * @return 提示文本
     */
    private String getCancelVoteMessage(Boolean voteType) {
        return voteType ? "取消回答点赞成功" : "取消回答点踩成功";
    }

    /**
     * 获取投票成功的提示信息
     * @param voteType 投票类型
     * @return 提示文本
     */
    private String getVoteSuccessMessage(Boolean voteType) {
        return voteType ? "回答点赞成功" : "回答点踩成功";
    }

    /**
     * 创建新的回答投票记录
     * @param answer 回答对象
     * @param user 用户对象
     * @param voteType 投票类型
     * @return 操作结果提示
     */
    private String createNewVote(Answer answer, User user, Boolean voteType) {
        AnswerVote newVote = new AnswerVote();
        newVote.setUser(user);
        newVote.setAnswer(answer);
        newVote.setVoteType(voteType);
        answerVoteRepository.save(newVote);
        return voteType ? "回答点赞操作成功" : "回答点踩操作成功";
    }
}