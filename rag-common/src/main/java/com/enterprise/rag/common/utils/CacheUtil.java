package com.enterprise.rag.common.utils;

import com.alibaba.fastjson2.JSON;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.concurrent.TimeUnit;

/**
 * 缓存工具类
 */
@Slf4j
@Component
public class CacheUtil {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    public void set(String key, Object value, long timeout, TimeUnit unit) {
        try {
            stringRedisTemplate.opsForValue().set(key, JSON.toJSONString(value), timeout, unit);
        } catch (Exception e) {
            log.error("Redis set error: {}", e.getMessage(), e);
        }
    }

    public void set(String key, Object value) {
        try {
            stringRedisTemplate.opsForValue().set(key, JSON.toJSONString(value));
        } catch (Exception e) {
            log.error("Redis set error: {}", e.getMessage(), e);
        }
    }

    public <T> T get(String key, Class<T> clazz) {
        try {
            String value = stringRedisTemplate.opsForValue().get(key);
            if (value == null) {
                return null;
            }
            return JSON.parseObject(value, clazz);
        } catch (Exception e) {
            log.error("Redis get error: {}", e.getMessage(), e);
            return null;
        }
    }

    public String get(String key) {
        try {
            return stringRedisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.error("Redis get error: {}", e.getMessage(), e);
            return null;
        }
    }

    public void delete(String key) {
        try {
            stringRedisTemplate.delete(key);
        } catch (Exception e) {
            log.error("Redis delete error: {}", e.getMessage(), e);
        }
    }

    public boolean hasKey(String key) {
        try {
            return Boolean.TRUE.equals(stringRedisTemplate.hasKey(key));
        } catch (Exception e) {
            log.error("Redis hasKey error: {}", e.getMessage(), e);
            return false;
        }
    }

    public boolean expire(String key, long timeout, TimeUnit unit) {
        try {
            return Boolean.TRUE.equals(stringRedisTemplate.expire(key, timeout, unit));
        } catch (Exception e) {
            log.error("Redis expire error: {}", e.getMessage(), e);
            return false;
        }
    }
}
