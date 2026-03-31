package org.example.article.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 用户信息 DTO（用于微服务间通信）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserInfoDTO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    private Long id;
    private String username;
    private String password;
    private String nickname;
    private String avatar;
    private String role;
    private String email;
    private String phone;
    private String status;
    private String introduction;
    private String age;
    private String residence;
    private String sex;
}