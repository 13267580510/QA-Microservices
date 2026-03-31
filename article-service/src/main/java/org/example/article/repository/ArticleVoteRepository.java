package org.example.article.repository;

import org.example.article.model.ArticleVote;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ArticleVoteRepository extends JpaRepository<ArticleVote, Long> {
    Optional<ArticleVote> findByArticleIdAndUserId(Long articleId, Long userId);
    Integer countByArticleIdAndVoteType(Long articleId, Boolean voteType);
    void deleteAllByArticleId(Long articleId);
     Optional<ArticleVote> findByUserIdAndArticleId(Long userId, Long articleId);

    boolean existsByUserIdAndArticleId(Long userId, Long articleId);

    void deleteByUserIdAndArticleId(Long userId, Long articleId);


    // 新增：对应 service 中的方法，JPA 自动生成查询逻辑
    boolean existsByUserIdAndArticleIdAndVoteType(Long userId, Long articleId, Boolean voteType);
}
