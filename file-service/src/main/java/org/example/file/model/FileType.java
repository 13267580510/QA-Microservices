package org.example.file.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "file_type")
public class FileType {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id; 
    
    @Column(name = "category_name", nullable = false, unique = true)
    private String categoryName; 
    
    @Column(name = "create_time", nullable = false, updatable = false)
    private LocalDateTime createTime; 
    
    @PrePersist
    protected void onCreate() {
        createTime = LocalDateTime.now();
    }
}