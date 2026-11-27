package com.enterprise.rag.llm;

import com.enterprise.rag.framework.common.exception.BusinessException;
import com.enterprise.rag.llm.chat.ChatService;
import com.enterprise.rag.llm.embedding.EmbeddingService;
import com.enterprise.rag.llm.provider.*;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.concurrent.ConcurrentHashMap;

/**
 * LLM Provider 工厂
 */
@Slf4j
@Component
public class LlmProviderFactory {

    @Resource
    private LlmProperties llmProperties;

    private final ConcurrentHashMap<String, ChatService> chatServices = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, EmbeddingService> embeddingServices = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        llmProperties.getProviders().forEach((name, config) -> {
            // Ollama 本地模型不需要 API Key，直接初始化
            boolean isLocal = "ollama".equalsIgnoreCase(name);
            if (!isLocal && (config.getApiKey() == null || config.getApiKey().isEmpty())) {
                log.warn("LLM provider [{}] apiKey is empty, skip initialization", name);
                return;
            }
            try {
                BaseOpenAiCompatibleProvider provider = createProvider(name, config);
                chatServices.put(name, provider);
                embeddingServices.put(name, provider);
                log.info("LLM provider [{}] initialized successfully", name);
            } catch (Exception e) {
                log.error("Failed to initialize LLM provider [{}]: {}", name, e.getMessage());
            }
        });

        // 如果没有任何可用的 provider，初始化 Mock 作为兜底，方便测试流程
        if (chatServices.isEmpty()) {
            log.warn("No LLM provider configured, using Mock provider as fallback for testing");
            int dimension = llmProperties.getDefaultDimension() != null ? llmProperties.getDefaultDimension() : 1536;
            MockProvider mockProvider = new MockProvider(dimension);
            chatServices.put("mock", mockProvider);
            embeddingServices.put("mock", mockProvider);
            // 也作为默认 provider
            if (llmProperties.getDefaultProvider() != null) {
                chatServices.put(llmProperties.getDefaultProvider(), mockProvider);
                embeddingServices.put(llmProperties.getDefaultProvider(), mockProvider);
            }
        }
    }

    private BaseOpenAiCompatibleProvider createProvider(String name, LlmProperties.ProviderConfig config) {
        return switch (name.toLowerCase()) {
            case "openai" -> new OpenAiProvider(config);
            case "qwen", "tongyi", "dashscope" -> new QwenProvider(config);
            case "kimi", "moonshot" -> new KimiProvider(config);
            case "deepseek" -> new DeepSeekProvider(config);
            case "claude", "anthropic" -> new ClaudeProvider(config);
            case "ollama" -> new OllamaProvider(config);
            default -> new OpenAiProvider(config); // 默认按 OpenAI 兼容处理
        };
    }

    public ChatService getChatService(String provider) {
        String key = provider != null ? provider : llmProperties.getDefaultProvider();
        ChatService service = chatServices.get(key);
        if (service == null) {
            // 兜底：尝试使用默认 provider
            service = chatServices.get(llmProperties.getDefaultProvider());
        }
        if (service == null) {
            // 最后兜底：mock
            service = chatServices.get("mock");
        }
        if (service == null) {
            throw new BusinessException(1006, "LLM 提供商未配置: " + key);
        }
        return service;
    }

    public EmbeddingService getEmbeddingService(String provider) {
        String key = provider != null ? provider : llmProperties.getDefaultProvider();
        EmbeddingService service = embeddingServices.get(key);
        if (service == null) {
            // 兜底：尝试使用默认 provider
            service = embeddingServices.get(llmProperties.getDefaultProvider());
        }
        if (service == null) {
            // 最后兜底：mock
            service = embeddingServices.get("mock");
        }
        if (service == null) {
            throw new BusinessException(1004, "Embedding 提供商未配置: " + key);
        }
        return service;
    }

    public ChatService getDefaultChatService() {
        return getChatService(llmProperties.getDefaultProvider());
    }

    public EmbeddingService getDefaultEmbeddingService() {
        return getEmbeddingService(llmProperties.getDefaultProvider());
    }
}
