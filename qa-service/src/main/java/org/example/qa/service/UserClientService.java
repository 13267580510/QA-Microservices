package org.example.qa.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.example.qa.dto.UserInfoDTO;
import org.example.qa.feign.AuthServiceClient;
import org.example.qa.model.User;
import org.example.qa.model.UserAvatar;
import org.example.qa.dto.ApiResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * 用户客户端服务（通过 Feign 调用 auth-service）
 */
@Slf4j
@Service
public class UserClientService {

    @Autowired
    private AuthServiceClient authServiceClient;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 根据用户ID获取用户信息
     */
    public Optional<UserInfoDTO> findById(Long id) {
        try {
            log.debug("调用 auth-service 获取用户信息, userId: {}", id);
            ApiResponse response = authServiceClient.getUserById(id);

            log.debug("auth-service 响应: code={}, message={}, data={}",
                    response != null ? response.getStatus() : null,
                    response != null ? response.getMessage() : null,
                    response != null ? response.getData() : null);

            if (response != null && response.getStatus() == 200 && response.getData() != null) {
                // 使用 ObjectMapper 转换 LinkedHashMap 为 UserInfoDTO
                UserInfoDTO userInfo = objectMapper.convertValue(response.getData(), UserInfoDTO.class);
                log.debug("成功获取用户信息: userId={}, username={}", userInfo.getId(), userInfo.getUsername());
                return Optional.of(userInfo);
            } else {
                String errorMsg = response != null ? response.getMessage() : "响应为空";
                log.warn("获取用户信息失败: userId={}, message={}", id, errorMsg);
            }
        } catch (Exception e) {
            log.error("调用 auth-service 获取用户信息失败, userId: {}, error: {}", id, e.getMessage(), e);
        }
        return Optional.empty();
    }

//    /**
//     * 根据用户名获取用户信息
//     */
//    public Optional<User> findByUsername(String username) {
//        try {
//            log.debug("调用 auth-service 获取用户信息, username: {}", username);
//            ApiResponse response = authServiceClient.getUserByUsername(username);
//
//            if (response != null && response.getStatus() == 200 && response.getData() != null) {
//                UserInfoDTO userInfo = objectMapper.convertValue(response.getData(), UserInfoDTO.class);
//                log.debug("成功获取用户信息: userId={}, username={}", userInfo.getId(), userInfo.getUsername());
//                return Optional.of(convertToUser(userInfo));
//            } else {
//                String errorMsg = response != null ? response.getMessage() : "响应为空";
//                log.warn("获取用户信息失败: username={}, message={}", username, errorMsg);
//            }
//        } catch (Exception e) {
//            log.error("调用 auth-service 获取用户信息失败, username: {}, error: {}", username, e.getMessage(), e);
//        }
//        return Optional.empty();
//    }

    /**
     * 获取用户信息（返回 DTO）
     */
    public Optional<UserInfoDTO> getUserInfoById(Long id) {
        try {
            log.debug("调用 auth-service 获取用户信息, userId: {}", id);
            ApiResponse response = authServiceClient.getUserById(id);

            if (response != null && response.getStatus() == 200 && response.getData() != null) {
                UserInfoDTO userInfo = objectMapper.convertValue(response.getData(), UserInfoDTO.class);
                log.debug("成功获取用户信息: userId={}, username={}", userInfo.getId(), userInfo.getUsername());
                return Optional.of(userInfo);
            }
        } catch (Exception e) {
            log.error("调用 auth-service 获取用户信息失败, userId: {}, error: {}", id, e.getMessage(), e);
        }
        return Optional.empty();
    }

    /**
     * 验证用户是否存在
     */
    public boolean userExists(Long id) {
        try {
            ApiResponse response = authServiceClient.userExists(id);
            if (response != null && response.getStatus() == 200 && response.getData() != null) {
                @SuppressWarnings("unchecked")
                java.util.Map<String, Boolean> data = objectMapper.convertValue(response.getData(), java.util.Map.class);
                Boolean exists = data.getOrDefault("exists", false);
                log.debug("用户存在性验证: userId={}, exists={}", id, exists);
                return exists;
            }
            return false;
        } catch (Exception e) {
            log.error("调用 auth-service 验证用户存在性失败, userId: {}, error: {}", id, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 将 UserInfoDTO 转换为 User 实体
     */
    private User convertToUser(UserInfoDTO userInfo) {
        User user = new User();
        user.setId(userInfo.getId());
        user.setUsername(userInfo.getUsername());
        user.setPassword(userInfo.getPassword());
        user.setNickname(userInfo.getNickname());
        user.setEmail(userInfo.getEmail());
        user.setStatus(userInfo.getStatus());
        user.setIntroduction(userInfo.getIntroduction());
        user.setAge(userInfo.getAge());
        user.setResidence(userInfo.getResidence());

        // 处理性别转换
        if ("MAN".equalsIgnoreCase(userInfo.getSex())) {
            user.setSex(User.Gender.MAN);
        } else if ("WOMAN".equalsIgnoreCase(userInfo.getSex())) {
            user.setSex(User.Gender.WOMAN);
        } else {
            // 默认值
            user.setSex(User.Gender.MAN);
        }

        // 处理角色转换
        if ("ADMIN".equalsIgnoreCase(userInfo.getRole())) {
            user.setRole(User.UserRole.ADMIN);
        } else {
            user.setRole(User.UserRole.USER);
        }

        // 处理头像 - 创建 UserAvatar 对象
        if (userInfo.getAvatar() != null && !userInfo.getAvatar().isEmpty()) {
            UserAvatar userAvatar = new UserAvatar(user, userInfo.getAvatar());
            user.setUserAvatar(userAvatar);
        }

        return user;
    }
}