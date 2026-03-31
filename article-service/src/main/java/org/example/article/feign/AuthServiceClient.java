package org.example.article.feign;

import org.example.article.dto.UserInfoDTO;
import org.example.common.Res.ApiResponse;
import org.example.common.Res.ResponseStatus;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Map;

/**
 * 认证服务 Feign Client
 */
@FeignClient(name = "auth-service", path = "/auth")
public interface AuthServiceClient {
    
    /**
     * 根据用户ID获取用户信息
     * 注意：auth-service 返回的是 ApiResponse 包装
     */
    @GetMapping("/user/{id}")
    ApiResponse getUserById(@PathVariable("id") Long id);
    
    /**
     * 根据用户名获取用户信息
     * 注意：auth-service 返回的是 ApiResponse 包装
     */
    @GetMapping("/user/username/{username}")
    ApiResponse getUserByUsername(@PathVariable("username") String username);
    
    /**
     * 验证用户是否存在
     * 注意：auth-service 返回的是 ApiResponse 包装
     */
    @GetMapping("/user/exists/{id}")
    ApiResponse userExists(@PathVariable("id") Long id);
}