package org.example.backend.dto;

import org.example.backend.model.Article;
import org.example.backend.model.Article.ArticleStatus;
import org.example.backend.model.User;
import org.example.backend.service.UserService;

import java.time.LocalDateTime;

/**
 * 管理员后台文章列表展示DTO（适配Article实体仅含userId）
 */
public class AdminArticleListDTO {
    // 文章核心字段（与Article实体对应）
    private Long id;
    private String title;
    private String summary;
    private String coverImage;
    private ArticleStatus status;
    private Long userId; // 文章作者ID（直接取自Article）
    private String authorName; // 作者昵称（通过UserService查询获取）
    private Integer viewCount;
    private Integer likeCount;
    private LocalDateTime createdAt;

    // 空参构造（JPA/序列化需要）
    public AdminArticleListDTO() {
    }

    // 全参构造（方便构建）
    public AdminArticleListDTO(Long id, String title, String summary, String coverImage,
                               ArticleStatus status, Long userId, String authorName, Integer viewCount,
                               Integer likeCount, LocalDateTime createdAt) {
        this.id = id;
        this.title = title;
        this.summary = summary;
        this.coverImage = coverImage;
        this.status = status;
        this.userId = userId;
        this.authorName = authorName;
        this.viewCount = viewCount;
        this.likeCount = likeCount;
        this.createdAt = createdAt;
    }

    // 核心：从Article实体转换为DTO（新增UserService参数，用于查询作者名称）
    // 沿用项目风格，通过userId查询用户信息
    public static AdminArticleListDTO fromArticle(Article article, UserService userService) {
        if (article == null) {
            return null;
        }

        // 调用UserService的findUserById方法获取作者信息
        String authorName = "未知用户";
        if (article.getUserId() != null && userService != null) {
            User user = userService.findUserById(article.getUserId());
            if (user != null) {
                authorName = user.getNickname();
            }
        }

        return new AdminArticleListDTO(
                article.getId(),
                article.getTitle(),
                article.getSummary(),
                article.getCoverImage(),
                article.getStatus(),
                article.getUserId(),
                authorName,
                article.getViewCount(),
                article.getLikeCount(),
                article.getCreatedAt()
        );
    }

    // Getter和Setter（全字段，方便序列化和前端获取数据）
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }


    public String getCoverImage() {
        return coverImage;
    }

    public void setCoverImage(String coverImage) {
        this.coverImage = coverImage;
    }

    public ArticleStatus getStatus() {
        return status;
    }

    public void setStatus(ArticleStatus status) {
        this.status = status;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getAuthorName() {
        return authorName;
    }

    public void setAuthorName(String authorName) {
        this.authorName = authorName;
    }

    public Integer getViewCount() {
        return viewCount;
    }

    public void setViewCount(Integer viewCount) {
        this.viewCount = viewCount;
    }

    public Integer getLikeCount() {
        return likeCount;
    }

    public void setLikeCount(Integer likeCount) {
        this.likeCount = likeCount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}