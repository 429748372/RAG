package com.enterprise.rag.api.controller;

import com.enterprise.rag.framework.common.pojo.CommonResult;
import com.enterprise.rag.domain.dto.QaRequestDTO;
import com.enterprise.rag.domain.vo.QaAnswerVO;
import com.enterprise.rag.service.QaService;
import com.enterprise.rag.service.VoiceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;

/**
 * 语音问答 API
 *
 * 功能：
 * 1. /v1/voice/ask - 语音提问 + 文字回答（ASR + QA）
 * 2. /v1/voice/ask-audio - 语音提问 + 语音回答（ASR + QA + TTS）
 * 3. /v1/voice/tts - 纯文字转语音
 * 4. /v1/voice/asr - 纯语音转文字
 */
@Slf4j
@RestController
@RequestMapping("/v1/voice")
public class VoiceQaController {

    @Resource
    private QaService qaService;

    @Resource(name = "volcengineVoiceService")
    private VoiceService voiceService;

    /**
     * 语音提问，返回文字回答
     * 上传音频 → ASR 识别 → QA 回答 → 返回文字
     */
    @PostMapping("/ask")
    public CommonResult<QaAnswerVO> voiceAsk(@RequestParam("kbId") Long kbId,
                                       @RequestParam("audio") MultipartFile audio,
                                       @RequestParam(value = "sessionId", required = false) String sessionId,
                                       @RequestHeader("X-API-Key") String apiKey) {
        try {
            // 1. ASR 语音识别
            String audioFormat = getAudioFormat(audio.getOriginalFilename());
            String question = voiceService.speechToText(audio.getBytes(), audioFormat);
            log.info("语音识别结果：{}", question);

            // 2. 问答
            QaRequestDTO dto = new QaRequestDTO();
            dto.setKbId(kbId);
            dto.setQuestion(question);
            dto.setSessionId(sessionId);

            Long userId = 1L; // TODO: 从 API Key 解析用户
            QaAnswerVO answer = qaService.ask(dto, userId);

            return CommonResult.success(answer);

        } catch (Exception e) {
            log.error("语音问答失败：{}", e.getMessage(), e);
            return CommonResult.error(500, "语音问答失败：" + e.getMessage());
        }
    }

    /**
     * 语音提问，返回语音回答（完整语音链路）
     * 上传音频 → ASR 识别 → QA 回答 → TTS 合成 → 返回音频
     */
    @PostMapping("/ask-audio")
    public ResponseEntity<byte[]> voiceAskAudio(
            @RequestParam("kbId") Long kbId,
            @RequestParam("audio") MultipartFile audio,
            @RequestParam(value = "sessionId", required = false) String sessionId,
            @RequestParam(value = "voiceType", defaultValue = "zh_female_wanwan") String voiceType,
            @RequestHeader("X-API-Key") String apiKey) {
        try {
            // 1. ASR 语音识别
            String audioFormat = getAudioFormat(audio.getOriginalFilename());
            String question = voiceService.speechToText(audio.getBytes(), audioFormat);
            log.info("语音识别结果：{}", question);

            // 2. 问答
            QaRequestDTO dto = new QaRequestDTO();
            dto.setKbId(kbId);
            dto.setQuestion(question);
            dto.setSessionId(sessionId);

            Long userId = 1L;
            QaAnswerVO answer = qaService.ask(dto, userId);

            // 3. TTS 语音合成
            byte[] audioData = voiceService.textToSpeech(answer.getAnswer(), voiceType);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("audio/mpeg"));
            headers.setContentLength(audioData.length);
            headers.set("X-Question", new String(question.getBytes("UTF-8"), "ISO-8859-1"));
            headers.set("X-Answer-Length", String.valueOf(answer.getAnswer().length()));

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(audioData);

        } catch (Exception e) {
            log.error("语音问答（音频返回）失败：{}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * 纯语音识别（ASR）
     */
    @PostMapping("/asr")
    public CommonResult<String> asr(@RequestParam("audio") MultipartFile audio) {
        try {
            String audioFormat = getAudioFormat(audio.getOriginalFilename());
            String text = voiceService.speechToText(audio.getBytes(), audioFormat);
            return CommonResult.success(text);
        } catch (Exception e) {
            log.error("ASR 失败：{}", e.getMessage(), e);
            return CommonResult.error(500, "语音识别失败：" + e.getMessage());
        }
    }

    /**
     * 纯语音合成（TTS）
     */
    @PostMapping("/tts")
    public ResponseEntity<byte[]> tts(@RequestParam("text") String text,
                                      @RequestParam(value = "voiceType", defaultValue = "zh_female_wanwan") String voiceType) {
        try {
            byte[] audioData = voiceService.textToSpeech(text, voiceType);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("audio/mpeg"));
            headers.setContentLength(audioData.length);

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(audioData);

        } catch (Exception e) {
            log.error("TTS 失败：{}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }

    private String getAudioFormat(String fileName) {
        if (fileName == null) return "wav";
        int dotIdx = fileName.lastIndexOf('.');
        if (dotIdx < 0) return "wav";
        String ext = fileName.substring(dotIdx + 1).toLowerCase();
        return switch (ext) {
            case "mp3", "wav", "m4a", "flac", "ogg", "amr" -> ext;
            default -> "wav";
        };
    }
}
