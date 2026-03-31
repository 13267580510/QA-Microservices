package org.example.article.service;

import org.example.article.model.ArticleImage;
import org.example.article.repository.ArticleImageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class ArticleImageService {
    @Autowired
    private ArticleImageRepository articleImageRepository;

    @Autowired
    private ImageUploadService imageUploadService;

    public List<String> getImageUrlsByArticleId(Long articleId) {
        return articleImageRepository.findImageUrlsByArticleId(articleId);
    }

    @Transactional
    public void saveImage(Long articleId, String imageUrl) {
        ArticleImage articleImage = new ArticleImage();
        articleImage.setArticleId(articleId);
        articleImage.setImageUrl(imageUrl);
        articleImageRepository.save(articleImage);
    }

    @Transactional
    public Map<String, Object> deleteImageById(Long imageId, Long articleId) {
        try {
            ArticleImage image = articleImageRepository.findById(imageId)
                    .orElseThrow(() -> new RuntimeException("图片不存在"));

            if (!image.getArticleId().equals(articleId)) {
                return Map.of("success", false, "message", "图片不属于该文章");
            }

            articleImageRepository.delete(image);
            return Map.of("success", true);
        } catch (Exception e) {
            return Map.of("success", false, "message", e.getMessage());
        }
    }

    @Transactional
    public void deleteImagesByArticleId(Long articleId) {
        articleImageRepository.deleteByArticleId(articleId);
    }
}