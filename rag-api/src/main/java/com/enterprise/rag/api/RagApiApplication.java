package com.enterprise.rag.api;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * RAG 开放 API 启动类
 */
@SpringBootApplication(scanBasePackages = "com.enterprise.rag")
@MapperScan("com.enterprise.rag.mapper")
@EnableAsync
public class RagApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(RagApiApplication.class, args);
        System.out.println("\n" +
                "╔═══════════════════════════════════════╗\n" +
                "║  Enterprise RAG Framework API        ║\n" +
                "║  企业级知识库开放API 启动成功!       ║\n" +
                "║  http://localhost:8081               ║\n" +
                "╚═══════════════════════════════════════╝\n");
    }
}
