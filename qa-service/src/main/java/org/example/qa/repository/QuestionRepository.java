package org.example.qa.repository;

import org.example.qa.model.Question;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;


@Repository
public interface QuestionRepository extends JpaRepository<Question, Long> {

    // 修改：使用 userId 而不是 authorId
    Page<Question> findByUserIdAndStatus(Long userId, String status, Pageable pageable);

    // 修改：使用 userId 而不是 authorId
    Page<Question> findByUserId(Long userId, Pageable pageable);

    Optional<Question> findById(Long questionId);

    @Query("SELECT q FROM Question q " +
            "WHERE q.status = 'NORMAL' " +
            "AND (LOWER(q.title) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(q.content.content) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<Question> searchQuestions(@Param("keyword") String keyword, Pageable pageable);

    // 注意：这个方法名已经正确，直接使用 userId
    @Query("SELECT q FROM Question q " +
            "WHERE q.userId = :userId " +
            "AND (LOWER(q.title) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(q.content.content) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<Question> findByUserIdAndKeyword(@Param("userId") Long userId, @Param("keyword") String keyword, Pageable pageable);

    // 修改：使用 userId 而不是 authorId
    @Query("SELECT q FROM Question q " +
            "WHERE q.userId = :userId AND q.status = :status " +
            "AND (LOWER(q.title) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(q.content.content) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<Question> findByUserIdAndStatusAndKeyword(@Param("userId") Long userId,
                                                   @Param("status") String status,
                                                   @Param("keyword") String keyword,
                                                   Pageable pageable);

    // 修改：使用 userId 而不是 authorId
    @Query("SELECT q FROM Question q WHERE " +
            "(:status IS NULL OR q.status = :status) AND " +
            "(:isReported IS NULL OR (q.reportCount > 0 AND :isReported = true) OR (q.reportCount = 0 AND :isReported = false)) AND " +
            "(:userId IS NULL OR q.userId = :userId) AND " +
            "(:title IS NULL OR q.title LIKE %:title%) AND " +
            "(:content IS NULL OR q.content.content LIKE %:content%)")
    List<Question> findQuestions(
            @Param("status") Question.QuestionStatus status,
            @Param("isReported") Boolean isReported,
            @Param("userId") Long userId,
            @Param("title") String title,
            @Param("content") String content
    );

    // 修改：使用 userId 而不是 authorId
    @Query("SELECT q FROM Question q WHERE " +
            "(:status IS NULL OR q.status = :status) AND " +
            "(:isReported IS NULL OR (q.reportCount > 0 AND :isReported = true) OR (q.reportCount = 0 AND :isReported = false)) AND " +
            "(:userId IS NULL OR q.userId = :userId) AND " +
            "(:title IS NULL OR q.title LIKE %:title%) AND " +
            "(:content IS NULL OR q.content.content LIKE %:content%)")
    Page<Question> findQuestionsWithPagination(
            @Param("status") Question.QuestionStatus status,
            @Param("isReported") Boolean isReported,
            @Param("userId") Long userId,
            @Param("title") String title,
            @Param("content") String content,
            Pageable pageable
    );

    // 修改：使用 userId 而不是 author_id
    Integer countByUserId(Long userId);

    // 修改：这个方法保持不变，因为它不需要 userId
    @Query("SELECT DISTINCT q FROM Question q " +
            "LEFT JOIN FETCH q.content " +
            "WHERE q.status = :status " +
            "ORDER BY q.likeCount DESC, q.viewCount DESC")
    List<Question> findTop30ByStatusOrderByLikeCountDescViewCountDesc(@Param("status") Question.QuestionStatus status);
}