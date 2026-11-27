package com.enterprise.rag.admin;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * RAG 管理后台启动类
 */
@SpringBootApplication(scanBasePackages = "com.enterprise.rag")
@MapperScan("com.enterprise.rag.mapper")
@EnableAsync
public class RagAdminApplication {

    public static void main(String[] args) {
        SpringApplication.run(RagAdminApplication.class, args);
        System.out.println("\n" +
                "╔═══════════════════════════════════════╗\n" +
                "║  Enterprise RAG Framework Admin      ║\n" +
                "║  企业级知识库管理后台 启动成功!       ║\n" +
                "║  http://localhost:8080               ║\n" +
                "╚═══════════════════════════════════════╝\n");
    }
}
