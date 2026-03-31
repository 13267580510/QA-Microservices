package org.example.article.dto;



import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.article.model.Article;
import org.example.article.model.ArticleImage;
import org.example.article.model.ArticleStatus;
import org.example.article.model.ArticleVote;
import org.example.article.service.ArticleImageService;

import java.time.LocalDateTime;
import java.util.List;
@Data  // 自动生成 getter/setter/toString/equals/hashCode
@NoArgsConstructor  // 生成空参构造
public class ArticleResponseDTO {
    private Long id;
    private Long userId;
    private String title;
    private String summary;
    private String coverImage;
    private ArticleStatus status;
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


}