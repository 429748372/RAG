package com.enterprise.rag.llm.chat;

/**
 * Chat 服务接口
 */
public interface ChatService {

    /**
     * 同步对话
     */
    ChatResponse chat(ChatRequest request);

    /**
     * 流式对话（回调方式）
     */
    default void chatStream(ChatRequest request, StreamCallback callback) {
        ChatResponse response = chat(request);
        callback.onComplete(response);
    }

    /**
     * 流式回调接口
     */
    interface StreamCallback {
        default void onDelta(String delta) {}
        default void onComplete(ChatResponse response) {}
        default void onError(Throwable e) {}
    }
}
