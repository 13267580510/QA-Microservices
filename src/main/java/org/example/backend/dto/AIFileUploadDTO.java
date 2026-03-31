package org.example.backend.dto;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;
@Data
public class AIFileUploadDTO {
    private String sessionId;
    private MultipartFile file;
    private String fileType; // txt, pdf, doc, docx, image等
    private String description;
}
