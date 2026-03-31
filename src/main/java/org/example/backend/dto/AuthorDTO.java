
package org.example.backend.dto;

import java.io.Serializable;

public record AuthorDTO(
        Long id,
        String username,
        String nickname,
        String avatar
) implements Serializable {}