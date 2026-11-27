package com.enterprise.rag.common.utils;

import cn.hutool.core.util.IdUtil;

/**
 * ID 生成器
 */
public final class IdGenerator {

    private IdGenerator() {}

    public static Long nextId() {
        return IdUtil.getSnowflakeNextId();
    }

    public static String nextIdStr() {
        return IdUtil.getSnowflakeNextIdStr();
    }

    public static String uuid() {
        return IdUtil.fastSimpleUUID();
    }
}
