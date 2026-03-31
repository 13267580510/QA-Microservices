
package org.example.qa.dto;

import java.io.Serializable;

public record AuthorDTO(
        Long id,
        String nickname,
        String avatar
) implements Serializable {}