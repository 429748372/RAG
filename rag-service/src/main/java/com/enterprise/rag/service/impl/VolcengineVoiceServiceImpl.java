package com.enterprise.rag.service.impl;

import com.enterprise.rag.service.VoiceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.PostConstruct;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 火山引擎（豆包）语音服务实现
 * 支持 ASR（语音识别）和 TTS（语音合成）
 *
 * 使用火山引擎 Ark API 的语音能力
 * 文档：https://www.volcengine.com/docs/6458
 */
@Slf4j
@Service("volcengineVoiceService")
@ConditionalOnProperty(prefix = "rag.voice", name = "provider", havingValue = "volcengine", matchIfMissing = false)
public class VolcengineVoiceServiceImpl implements VoiceService {

    @Value("${rag.voice.volcengine.api-key:}")
    private String apiKey;

    @Value("${rag.voice.volcengine.asr-url:https://openspeech.bytedance.com/api/v1/asr}")
    private String asrUrl;

    @Value("${rag.voice.volcengine.tts-url:https://openspeech.bytedance.com/api/v1/tts}")
    private String ttsUrl;

    @Value("${rag.voice.volcengine.app-id:}")
    private String appId;

    private boolean available = false;

    @PostConstruct
    public void init() {
        available = apiKey != null && !apiKey.isEmpty();
        if (available) {
            log.info("火山引擎语音服务初始化成功");
        } else {
            log.warn("火山引擎语音服务未配置（缺少 API Key）");
        }
    }

    @Override
    public String speechToText(byte[] audioData, String audioFormat) {
        if (!available) {
            throw new RuntimeException("语音服务未配置");
        }

        try {
            log.info("ASR 语音识别：audioFormat={}, size={} bytes", audioFormat, audioData.length);

            // 火山引擎 ASR API 调用
            // 注：实际使用时请根据最新 API 文档调整请求格式
            String result = callVolcengineApi(asrUrl, audioData, audioFormat, true);

            log.info("ASR 识别结果：{}", result);
            return result;

        } catch (Exception e) {
            log.error("ASR 语音识别失败：{}", e.getMessage(), e);
            throw new RuntimeException("语音识别失败：" + e.getMessage(), e);
        }
    }

    @Override
    public byte[] textToSpeech(String text, String voiceType) {
        if (!available) {
            throw new RuntimeException("语音服务未配置");
        }

        try {
            log.info("TTS 语音合成：text={}, voice={}", text.substring(0, Math.min(30, text.length())), voiceType);

            byte[] result = callVolcengineTts(text, voiceType != null ? voiceType : "zh_female_wanwan");

            log.info("TTS 合成完成：size={} bytes", result.length);
            return result;

        } catch (Exception e) {
            log.error("TTS 语音合成失败：{}", e.getMessage(), e);
            throw new RuntimeException("语音合成失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean isAvailable() {
        return available;
    }

    /**
     * 调用火山引擎 ASR API
     */
    private String callVolcengineApi(String apiUrl, byte[] audioData, String format, boolean isAsr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(apiUrl).openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Authorization", "Bearer; " + apiKey);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setDoOutput(true);

        // 构造 JSON 请求体（base64 编码音频）
        String base64Audio = java.util.Base64.getEncoder().encodeToString(audioData);
        String jsonBody = String.format("""
                {
                  "app": {
                    "appid": "%s",
                    "token": "%s",
                    "cluster": "volcano_icl"
                  },
                  "user": {
                    "uid": "rag_user"
                  },
                  "audio": {
                    "format": "%s",
                    "rate": 16000,
                    "bits": 16,
                    "channel": 1,
                    "codec": "raw",
                    "data": "%s"
                  }
                }
                """, appId, apiKey, format, base64Audio);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(jsonBody.getBytes("UTF-8"));
        }

        int responseCode = conn.getResponseCode();
        StringBuilder response = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(responseCode >= 400 ? conn.getErrorStream() : conn.getInputStream(), "UTF-8"))) {
            String line;
            while ((line = br.readLine()) != null) {
                response.append(line);
            }
        }

        if (responseCode >= 400) {
            throw new RuntimeException("API 错误：" + responseCode + " - " + response);
        }

        // 解析结果（简化处理，实际应解析 JSON 获取 recognition.result）
        com.alibaba.fastjson2.JSONObject obj = com.alibaba.fastjson2.JSONObject.parseObject(response.toString());
        if (obj.containsKey("result")) {
            return obj.getString("result");
        }
        // 兼容不同返回格式
        if (obj.containsKey("resp")) {
            return obj.getJSONObject("resp").getString("result");
        }
        return response.toString();
    }

    /**
     * 调用火山引擎 TTS API
     */
    private byte[] callVolcengineTts(String text, String voiceType) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(ttsUrl).openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Authorization", "Bearer; " + apiKey);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setDoOutput(true);

        String jsonBody = String.format("""
                {
                  "app": {
                    "appid": "%s",
                    "token": "%s",
                    "cluster": "volcano_icl"
                  },
                  "user": {
                    "uid": "rag_user"
                  },
                  "audio": {
                    "voice_type": "%s",
                    "encoding": "mp3",
                    "speed_ratio": 1.0,
                    "volume_ratio": 1.0,
                    "pitch_ratio": 1.0
                  },
                  "request": {
                    "reqid": "%d",
                    "text": "%s",
                    "operation": "query"
                  }
                }
                """, appId, apiKey, voiceType, System.currentTimeMillis(), text);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(jsonBody.getBytes("UTF-8"));
        }

        int responseCode = conn.getResponseCode();
        if (responseCode >= 400) {
            StringBuilder error = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getErrorStream(), "UTF-8"))) {
                String line;
                while ((line = br.readLine()) != null) {
                    error.append(line);
                }
            }
            throw new RuntimeException("TTS API 错误：" + responseCode + " - " + error);
        }

        // 读取返回的音频数据
        try (InputStream is = conn.getInputStream()) {
            return is.readAllBytes();
        }
    }
}
