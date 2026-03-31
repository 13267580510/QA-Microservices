package org.example.backend.dto;

import org.example.backend.model.Article;
import org.example.backend.model.ArticleImage;
import org.example.backend.model.ArticleVote;
import org.example.backend.service.ArticleImageService;

import java.time.LocalDateTime;
import java.util.List;

public class ArticleResponseDTO {
    private Long id;
    private Long userId;
    private String title;
    private String summary;
    private String coverImage;
    private Article.ArticleStatus status;
    private Long categoryId;
    private int visibility;
    private Integer viewCount;
    private Integer likeCount;
    private Integer collectCount;
    private Boolean isTop;
    private Boolean isFeatured;
    private Boolean isOriginal;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<String> imageUrls;



    public static ArticleResponseDTO fromArticle(Article article ,ArticleImageService articleImageService) {
        ArticleResponseDTO dto = new ArticleResponseDTO();
        dto.setId(article.getId());
        dto.setUserId(article.getUserId());
        dto.setTitle(article.getTitle());
        dto.setSummary(article.getSummary());
        dto.setCoverImage(article.getCoverImage());
        dto.setStatus(article.getStatus());
        dto.setVisibility(article.getVisibility());
        dto.setCategoryId(article.getCategoryId());
        dto.setViewCount(article.getViewCount());
        dto.setLikeCount(article.getLikeCount());
        dto.setCollectCount(article.getCollectCount());
        dto.setIsTop(article.getIsTop());
        dto.setIsFeatured(article.getIsFeatured());
        dto.setIsOriginal(article.getIsOriginal());
        dto.setCreatedAt(article.getCreatedAt());
        dto.setUpdatedAt(article.getUpdatedAt());

        // 获取文章图片URL
        List<String> imageUrls = articleImageService.getImageUrlsByArticleId(article.getId());
        dto.setImageUrls(imageUrls);

        return dto;
    }

    // ========== 原有 Getters and Setters ==========
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getCoverImage() { return coverImage; }
    public void setCoverImage(String coverImage) { this.coverImage = coverImage; }
    public Article.ArticleStatus getStatus() { return status; }
    public void setStatus(Article.ArticleStatus status) { this.status = status; }
    public int getVisibility() { return visibility; }
    public void setVisibility(int visibility) { this.visibility = visibility; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public Integer getViewCount() { return viewCount; }
    public void setViewCount(Integer viewCount) { this.viewCount = viewCount; }
    public Integer getLikeCount() { return likeCount; }
    public void setLikeCount(Integer likeCount) { this.likeCount = likeCount; }
    public Integer getCollectCount() { return collectCount; }
    public void setCollectCount(Integer collectCount) { this.collectCount = collectCount; }
    public Boolean getIsTop() { return isTop; }
    public void setIsTop(Boolean isTop) { this.isTop = isTop; }
    public Boolean getIsFeatured() { return isFeatured; }
    public void setIsFeatured(Boolean isFeatured) { this.isFeatured = isFeatured; }
    public Boolean getIsOriginal() { return isOriginal; }
    public void setIsOriginal(Boolean isOriginal) { this.isOriginal = isOriginal; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public List<String> getImageUrls() { return imageUrls; }
    public void setImageUrls(List<String> imageUrls) { this.imageUrls = imageUrls; }


}