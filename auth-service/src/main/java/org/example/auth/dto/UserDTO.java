package org.example.auth.dto;

import org.example.auth.model.User;
import org.example.auth.model.UserAvatar;

import java.io.Serializable;
import java.util.List;
import java.util.stream.Collectors;

public record UserDTO(
        Long id,
        String username,
        String email,
        String role,
        String nickname,
        List<String> authorities,
        String status,
        String introduction,
        String age,
        String residence,
        String avatarPath,
        User.Gender sex // 添加性别字段
) implements Serializable {
    // 静态工厂方法：从 User 实体创建 DTO
    public static UserDTO fromUser(User user) {
        String avatarPath = null;
        if (user.getUserAvatar() != null) {
            avatarPath = user.getUserAvatar().getAvatarPath();
        }else{
            System.out.println("用户头像信息未空，设置为默认头像");
            avatarPath = "/uploads/avatars/21064cfd-3b15-4c93-9e2a-6d20703074fa.jpg";
        }
        return new UserDTO(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole().name(),
                user.getNickname(),
                mapAuthorities(user),
                user.getStatus(),
                user.getIntroduction(),
                user.getAge() != null ? user.getAge().toString() : null,
                user.getResidence(),
                avatarPath,
                user.getSex()
        );
    }

    // 私有辅助方法：映射权限列表
    private static List<String> mapAuthorities(User user) {
        return user.getAuthorities().stream()
                .map(authority -> authority.getAuthority())
                .collect(Collectors.toList());
    }

}
