package org.example.auth.controller;


import org.example.auth.dto.UserDTO;
import org.example.common.Res.ApiResponse;
import org.example.common.Res.ResponseStatus;

import org.example.auth.model.User;
import org.example.auth.model.UserRole;
import org.example.auth.service.UserService;
import org.example.auth.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/auth")
public class AuthController {
    
    @Autowired
    private UserService userService;
    
    @Autowired
    private AuthenticationManager authenticationManager;
    
    @Autowired
    private JwtUtils jwtUtils;
    @PostMapping("/register")
    public ResponseEntity<ApiResponse> register(@RequestBody User user) {
        try {
            StringBuilder errorMessage = new StringBuilder();

            if (user.getUsername() == null) {
                if (!errorMessage.isEmpty()) {
                    errorMessage.append(", ");
                }
                errorMessage.append("用户名");
            }
            if (user.getPassword() == null) {
                if (!errorMessage.isEmpty()) {
                    errorMessage.append(", ");
                }
                errorMessage.append("密码");
            }
            if (user.getEmail() == null) {
                if (!errorMessage.isEmpty()) {
                    errorMessage.append(", ");
                }
                errorMessage.append("邮箱");
            }
            if (user.getAge() == null) {
                if (!errorMessage.isEmpty()) {
                    errorMessage.append(", ");
                }
                errorMessage.append("年龄");
            }
            if (user.getResidence() == null) {
                if (!errorMessage.isEmpty()) {
                    errorMessage.append(", ");
                }
                errorMessage.append("居住地");
            }
            if (user.getSex() == null) {
                if (!errorMessage.isEmpty()) {
                    errorMessage.append(", ");
                }
                errorMessage.append("性别");
            }


            if (!errorMessage.isEmpty()) {
                errorMessage.append("为必填项");
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        errorMessage.toString()
                ));
            }
            System.out.println("sex:"+user.getSex());

            User userRe =  userService.register(user);
            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "注册成功",
                    userRe.getId()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiResponse.error(
                    ResponseStatus.INTERNAL_SERVER_ERROR.getCode(),
                    "注册失败，请稍后重试:"+e
            ));
        }
    }
    @PostMapping("/login")
    public ResponseEntity<ApiResponse> login(@RequestBody User user) {
        try {
            System.out.println("接收到登录请求，用户名: " + user.getUsername());

            if (user.getUsername() == null || user.getPassword() == null) {
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        "用户名或密码不能为空"
                ));
            }

            // 1. 查询用户
            User userResponse = (User) userService.loadUserByUsername(user.getUsername());

            if (userResponse == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error(
                        ResponseStatus.UNAUTHORIZED.getCode(),
                        "用户名或密码错误"
                ));
            }

            // 2. 检查账号状态
            if (!"ACTIVE".equals(userResponse.getStatus())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(
                        ResponseStatus.FORBIDDEN.getCode(),
                        "你的账号已被封禁，请联系管理员解封！"
                ));
            }

            // 3. 验证密码 - 关键修改：直接比较密码
            // 如果密码是明文存储
            if (!user.getPassword().equals(userResponse.getPassword())) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error(
                        ResponseStatus.UNAUTHORIZED.getCode(),
                        "用户名或密码错误"
                ));
            }

            // 4. 构建返回的 DTO
            UserDTO userDTO = UserDTO.fromUser(userResponse);

            // 5. 获取权限列表
            List<String> authorities = userResponse.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .collect(Collectors.toList());

            // 6. 生成 JWT
            String token = jwtUtils.generateToken(
                    userResponse.getId(),
                    userResponse.getUsername(),
                    authorities
            );

            System.out.println("用户登录成功: " + user.getUsername());

            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "登录成功",
                    Map.of("data", userDTO, "token", token)
            ));

        } catch (UsernameNotFoundException e) {
            System.err.println("用户不存在: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error(
                    ResponseStatus.UNAUTHORIZED.getCode(),
                    "用户名或密码错误"
            ));
        } catch (Exception e) {
            System.err.println("登录异常: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    "登录失败，请稍后重试"
            ));
        }
    }


        /**
     * 根据用户ID获取用户信息
     * @param id 用户ID
     * @return 用户信息
     */
    @GetMapping("/user/{id}")
    public ResponseEntity<ApiResponse> getUserById(@PathVariable("id") Long id) {
        try {
            UserDTO userOpt = userService.findById(id);
            System.out.println("已经查询到用户信息");
            if (userOpt!=null) {
                System.out.println("已经查询到用户信息");
                return ResponseEntity.ok(ApiResponse.success(200, "获取用户信息成功", userOpt));
            } else {
                return ResponseEntity.status(404).body(ApiResponse.error(404, "用户不存在"));
            }
        } catch (Exception e) {
            return ResponseEntity.status(500).body(ApiResponse.error(500, "获取用户信息失败: " + e.getMessage()));
        }
    }
    
    // 请求体类
    static class RegisterRequest {
        private String username;
        private String password;
        private String email;
        
        // getters and setters
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
    }
    
    static class LoginRequest {
        private String username;
        private String password;
        
        // getters and setters
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
    }
}
