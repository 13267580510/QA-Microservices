package org.example.article;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

import java.nio.file.Path;
import java.nio.file.Paths;

@SpringBootApplication
@EnableFeignClients  // 必须添加此注解
public class ArticleServiceApplication {
    public static void main(String[] args) {
        // 打印工作目录
        System.out.println("Application Working Directory: " + System.getProperty("user.dir"));

        // 打印项目路径
        Path currentPath = Paths.get("").toAbsolutePath();
        System.out.println("Application Path: " + currentPath);

        SpringApplication.run(ArticleServiceApplication.class, args);    }
}
