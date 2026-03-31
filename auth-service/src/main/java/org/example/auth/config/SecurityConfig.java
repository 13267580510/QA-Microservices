package org.example.auth.config;

import org.example.auth.filter.JwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    // 修改方式1：直接定义为数组
    private static final String[] WHITE_LIST = {
            "/auth/register",
            "/auth/login",
            "/auth/user/**",      // 这个会匹配 /auth/user/username/xxx
            "/auth/internal/**",   // 可选：专门用于内部调用
            "/actuator/health"     // 可选：健康检查
    };

    // 或者从配置文件读取（确保配置文件中的格式正确）
    // @Value("${security.white-list:/auth/register,/auth/login,/auth/user/**}")
    // private String[] whiteList;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        // 使用 WHITE_LIST 数组
                        .requestMatchers(WHITE_LIST).permitAll()
                        // 其他所有请求都需要认证
                        .anyRequest().authenticated()
                );

        // 在 JWT 过滤器之前添加一个内部请求过滤器（可选）
        // http.addFilterBefore(internalRequestFilter(), JwtAuthenticationFilter.class);
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // 强烈建议使用 BCryptPasswordEncoder 而不是 NoOpPasswordEncoder
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    // 可选：添加内部请求过滤器
    // @Bean
    // public InternalRequestFilter internalRequestFilter() {
    //     return new InternalRequestFilter();
    // }
}