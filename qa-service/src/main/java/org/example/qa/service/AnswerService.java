package org.example.qa.service;

import org.example.qa.dto.UserInfoDTO;
import org.example.qa.model.Answer;
import org.example.qa.model.AnswerComment;
import org.example.qa.model.AnswerImage;
import org.example.qa.model.AnswerVote;
import org.example.qa.model.Question;
import org.example.qa.model.User;
import org.example.qa.repository.AnswerRepository;
import org.example.qa.repository.AnswerCommentRepository;
import org.example.qa.repository.AnswerImageRepository;
import org.example.qa.repository.AnswerVoteRepository;
import org.example.qa.repository.QuestionRepository;
import org.example.qa.service.UserClientService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class AnswerService {
    
    @Autowired
    private AnswerRepository answerRepository;
    
    @Autowired
    private AnswerCommentRepository answerCommentRepository;
    
    @Autowired
    private AnswerImageRepository answerImageRepository;
    
    @Autowired
    private AnswerVoteRepository answerVoteRepository;
    
    @Autowired
    private QuestionRepository questionRepository;
    
    @Autowired
    private UserClientService userClientService;
    
    @Transactional
    public Answer createAnswer(Answer answer, Long questionId, Long userId, List<String> imageUrls) {
        // 设置问题关联
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new RuntimeException("问题不存在"));
        answer.setQuestion(question);
        
        // 设置作者关联
        UserInfoDTO author = userClientService.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        answer.setUserId(author.getId());
        
        // 设置默认值
        answer.setAccepted(false);
        
        // 保存回答
        Answer savedAnswer = answerRepository.save(answer);
        
        // 保存回答图片
        if (imageUrls != null && !imageUrls.isEmpty()) {
            for (String imageUrl : imageUrls) {
                AnswerImage answerImage = new AnswerImage();
                answerImage.setAnswerId(savedAnswer.getId());
                answerImage.setImageUrl(imageUrl);
                answerImageRepository.save(answerImage);
            }
        }
        
        return savedAnswer;
    }
    
    public Answer getAnswerById(Long id) {
        return answerRepository.findById(id).orElse(null);
    }
    
    public Page<Answer> getAnswersByQuestionId(Long questionId, Pageable pageable) {
        return answerRepository.findByQuestionId(questionId, pageable);
    }
    
    public Page<Answer> getAnswersByUserId(Long userId, Pageable pageable) {
        return answerRepository.findByUserId(userId, pageable);
    }
    
    public List<AnswerImage> getAnswerImages(Long answerId) {
        return answerImageRepository.findByAnswerId(answerId);
    }
    
    @Transactional
    public Answer updateAnswer(Long id, String content) {
        Answer answer = answerRepository.findById(id).orElse(null);
        if (answer != null) {
            answer.setContent(content);
            answerRepository.save(answer);
        }
        return answer;
    }
    
    @Transactional
    public void deleteAnswer(Long id) {
        // 删除回答相关的所有数据
        answerImageRepository.deleteAllByAnswerId(id);
        answerCommentRepository.deleteAllByAnswerId(id);
        // 删除该回答的所有投票
        Answer answer = answerRepository.findById(id).orElse(null);
        if (answer != null) {
            answerVoteRepository.deleteAllByAnswer(answer);
        }
        answerRepository.deleteById(id);
    }
    

    @Transactional
    public String voteAnswer(Long answerId,Long userId,Boolean voteType) {
        // 1. 查找回答，不存在则抛异常
        Optional<Answer> answer = answerRepository.findById(answerId);
        // 2. 查找用户，不存在则抛异常
        Optional<UserInfoDTO> user = userClientService.findById(userId);



        // 4. 检查用户是否已对该回答投票
        Optional<AnswerVote> existingVote = answerVoteRepository.findByUserIdAndAnswerId(user.get().getId(), answerId);

        if (existingVote.isPresent()) {
            // 已有投票：处理取消/切换投票
            return handleExistingVote(existingVote.get(), voteType);
        } else {
            // 无投票：创建新投票记录

            return createNewVote(answer.get(), user.get(), voteType);
        }
    }

    private String createNewVote(Answer answer, UserInfoDTO user, Boolean voteType) {
        AnswerVote newVote = new AnswerVote();
        newVote.setUserId(user.getId());
        newVote.setAnswer(answer);
        newVote.setVoteType(voteType);
        answerVoteRepository.save(newVote);
        return voteType ? "回答点赞操作成功" : "回答点踩操作成功";
    }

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

    private String getCancelVoteMessage(Boolean voteType) {
        return voteType ? "取消回答点赞成功" : "取消回答点踩成功";
    }
    private String getVoteSuccessMessage(Boolean voteType) {
        return voteType ? "回答点赞成功" : "回答点踩成功";
    }

    private void updateAnswerVoteCount(Long answerId) {
        Answer answer = answerRepository.findById(answerId).orElse(null);
        if (answer != null) {
            Integer upvotes = answerVoteRepository.countByAnswerAndVoteType(answer, true);
            Integer downvotes = answerVoteRepository.countByAnswerAndVoteType(answer, false);
            int voteCount = upvotes - downvotes;
            answerRepository.save(answer);
        }
    }
    
    @Transactional
    public void acceptAnswer(Long answerId, Long questionId) {
        // 取消该问题的所有已接受回答
        List<Answer> answers = answerRepository.findByQuestionId(questionId, Pageable.unpaged()).getContent();
        for (Answer answer : answers) {
            answer.setAccepted(false);
            answerRepository.save(answer);
        }
        
        // 接受当前回答
        Answer answer = answerRepository.findById(answerId).orElse(null);
        if (answer != null) {
            answer.setAccepted(true);
            answerRepository.save(answer);
        }
    }
    
    @Transactional
    public AnswerComment addComment(Long answerId, Long userId, String username, String content) {
        AnswerComment comment = new AnswerComment();
        comment.setAnswerId(answerId);
        comment.setUserId(userId);
        comment.setUsername(username);
        comment.setContent(content);
        return answerCommentRepository.save(comment);
    }
    
    public List<AnswerComment> getCommentsByAnswerId(Long answerId) {
        return answerCommentRepository.findByAnswerId(answerId);
    }
}
