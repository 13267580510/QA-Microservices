package org.example.article.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
@Configuration  // 这个注解很重要
public class WebConfig implements WebMvcConfigurer {

    @Value("${upload.path}")
    private String uploadPath;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 确保路径格式正确
        String path = uploadPath;
        if (!path.endsWith("/")) {
            path = path + "/";
        }

        // 添加资源映射
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:" + path);

        // 打印配置信息，确认生效
        System.out.println("================== WebConfig 已加载 ==================");
        System.out.println("静态资源映射: /uploads/** -> file:" + path);
        System.out.println("====================================================");
    }
}