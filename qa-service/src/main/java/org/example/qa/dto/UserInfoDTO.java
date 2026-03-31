package org.example.qa.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 用户信息 DTO（用于微服务间通信）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)  // 忽略未知字段
public class UserInfoDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String username;
    private String password;
    private String nickname;

    // 使用 @JsonProperty 和 @JsonAlias 来处理字段名映射
    @JsonProperty("avatar")           // 序列化时使用 avatar
    @JsonAlias({"avatarPath", "avatar"})  // 反序列化时可以接受 avatarPath 或 avatar
    private String avatar;

    private String role;
    private String email;
    private String phone;
    private String status;
    private String introduction;
    private String age;
    private String residence;

    @JsonAlias({"sex", "gender"})     // 可以接受 sex 或 gender 字段
    private String sex;

    // 权限列表
    private List<String> authorities;

    /**
     * 辅助方法：检查用户是否拥有某个权限
     */
    public boolean hasAuthority(String authority) {
        return authorities != null && authorities.contains(authority);
    }

    /**
     * 辅助方法：获取显示名称（优先使用 nickname，否则使用 username）
     */
    public String getDisplayName() {
        return nickname != null && !nickname.isEmpty() ? nickname : username;
    }
}