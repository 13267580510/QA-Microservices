package org.example.backend.dto;

import org.example.backend.model.Article;
import org.example.backend.service.ArticleImageService;
import org.example.backend.service.ArticleService;

import java.time.LocalDateTime;
import java.util.List;

public class ArticleCollectedDTO {
    private Long id;
    private Long userId;
    private String title;
    private String summary;
    private String coverImage;
    private Long categoryId;
    private LocalDateTime createdAt;
    private List<String> imageUrls;
    private Integer viewCount;



    public static ArticleCollectedDTO fromArticle(Article article, ArticleImageService articleImageService) {
        ArticleCollectedDTO dto = new ArticleCollectedDTO();
        dto.setId(article.getId());
        dto.setUserId(article.getUserId());
        dto.setTitle(article.getTitle());
        dto.setSummary(article.getSummary());
        dto.setCoverImage(article.getCoverImage());
        dto.setCategoryId(article.getCategoryId());
        dto.setCreatedAt(article.getCreatedAt());
        dto.setViewCount(article.getViewCount());
        // 获取文章图片URL
        List<String> imageUrls = articleImageService.getImageUrlsByArticleId(article.getId());
        dto.setImageUrls(imageUrls);
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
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

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<String> getImageUrls() {
        return imageUrls;
    }

    public void setImageUrls(List<String> imageUrls) {
        this.imageUrls = imageUrls;
    }

    public Integer getViewCount() {
        return viewCount;
    }

    public void setViewCount(Integer viewCount) {
        this.viewCount = viewCount;
    }
}
