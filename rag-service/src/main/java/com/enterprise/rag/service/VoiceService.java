package com.enterprise.rag.service;

/**
 * 语音服务接口（ASR + TTS）
 *
 * ASR：Automatic Speech Recognition（语音识别，音频转文字）
 * TTS：Text To Speech（语音合成，文字转音频）
 *
 * 支持多种提供商，可插拔扩展
 */
public interface VoiceService {

    /**
     * 语音识别（ASR）：音频转文字
     *
     * @param audioData 音频数据（字节数组）
     * @param audioFormat 音频格式：wav, mp3, m4a 等
     * @return 识别出的文本内容
     */
    String speechToText(byte[] audioData, String audioFormat);

    /**
     * 语音合成（TTS）：文字转音频
     *
     * @param text 要合成的文字
     * @param voiceType 音色类型（可选，不同提供商支持不同音色）
     * @return 音频数据（字节数组）
     */
    byte[] textToSpeech(String text, String voiceType);

    /**
     * 是否支持该提供商
     */
    boolean isAvailable();
}
