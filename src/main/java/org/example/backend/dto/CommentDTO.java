// 3. 评论DTO（独立文件）
package org.example.backend.dto;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

public record CommentDTO(
        Long id,
        String content,
        LocalDateTime createdAt,
        AuthorDTO author,
        List<CommentDTO> childComments
) implements Serializable {}