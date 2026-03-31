package org.example.backend.dto;

public record ArticleCreateRequestDTO(
        String title,
        String summary,
        String content,
        String coverImage,
        String status,
        int visibility,
        String categoryId,
        Boolean isOriginal,
        String originalUrl
) {}