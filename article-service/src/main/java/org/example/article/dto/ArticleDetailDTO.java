package org.example.article.dto;

import org.example.article.model.Article;
import org.example.article.model.ArticleImage;
import org.example.article.model.ArticleStatus;
import org.example.article.service.ArticleImageService;
import org.example.article.dto.AuthorDTO;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

public class ArticleDetailDTO {
    private Long id;
    private AuthorDTO author;
    private String title;
    private String summary;
    private String content;
    private String coverImage;
    private  int visibility;
    private ArticleStatus status;
    private Long categoryId;
    private Integer viewCount;
    private Integer likeCount;
    private Integer collectCount;
    private Integer commentCount;
    private Integer shareCount;
    private Boolean isTop;
    private Boolean isFeatured;
    private Boolean isOriginal;
    private String originalUrl;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<String> imageUrls;
    private Boolean isCollected; // 当前用户是否收藏
    private Boolean voteStatus; // null-未投票，true-点赞，false-点踩

    public static ArticleDetailDTO fromArticle(Article article, ArticleImageService articleImageService, AuthorDTO author) {
        ArticleDetailDTO dto = new ArticleDetailDTO();
        dto.setId(article.getId());
        dto.setUserId(author);
        dto.setTitle(article.getTitle());
        dto.setSummary(article.getSummary());
        dto.setContent(article.getContent());
        dto.setCoverImage(article.getCoverImage());
        dto.setStatus(article.getStatus());
        dto.setVisibility(article.getVisibility());
        dto.setCategoryId(article.getCategoryId());
        dto.setViewCount(article.getViewCount());
        dto.setLikeCount(article.getLikeCount());
        dto.setCollectCount(article.getCollectCount());
        dto.setCommentCount(article.getCommentCount());
        dto.setShareCount(article.getShareCount());
        dto.setIsTop(article.getIsTop());
        dto.setIsFeatured(article.getIsFeatured());
        dto.setIsOriginal(article.getIsOriginal());
        dto.setOriginalUrl(article.getOriginalUrl());
        dto.setCreatedAt(article.getCreatedAt());
        dto.setUpdatedAt(article.getUpdatedAt());

        // 获取文章图片URL
        List<String> imageUrls = articleImageService.getImageUrlsByArticleId(article.getId());
        dto.setImageUrls(imageUrls);

        return dto;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public AuthorDTO getAuthor() { return author; }
    public void setUserId(AuthorDTO author) { this.author = author; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getCoverImage() { return coverImage; }
    public void setCoverImage(String coverImage) { this.coverImage = coverImage; }
    public ArticleStatus getStatus() { return status; }
    public void setStatus(ArticleStatus status) { this.status = status; }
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
    public Integer getCommentCount() { return commentCount; }
    public void setCommentCount(Integer commentCount) { this.commentCount = commentCount; }
    public Integer getShareCount() { return shareCount; }
    public void setShareCount(Integer shareCount) { this.shareCount = shareCount; }
    public Boolean getIsTop() { return isTop; }
    public void setIsTop(Boolean isTop) { this.isTop = isTop; }
    public Boolean getIsFeatured() { return isFeatured; }
    public void setIsFeatured(Boolean isFeatured) { this.isFeatured = isFeatured; }
    public Boolean getIsOriginal() { return isOriginal; }
    public void setIsOriginal(Boolean isOriginal) { this.isOriginal = isOriginal; }
    public String getOriginalUrl() { return originalUrl; }
    public void setOriginalUrl(String originalUrl) { this.originalUrl = originalUrl; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public List<String> getImageUrls() { return imageUrls; }
    public void setImageUrls(List<String> imageUrls) { this.imageUrls = imageUrls; }
    public Boolean getIsCollected() { return isCollected; }
    public void setIsCollected(Boolean isCollected) { this.isCollected = isCollected; }
    public Boolean getVoteStatus() { return voteStatus; }
    public void setVoteStatus(Boolean voteStatus) { this.voteStatus = voteStatus; }
}