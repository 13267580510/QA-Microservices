
package org.example.article.dto;

import java.io.Serializable;

public record AuthorDTO(
        Long id,
        String username,
        String nickname,
        String avatar
) implements Serializable {}