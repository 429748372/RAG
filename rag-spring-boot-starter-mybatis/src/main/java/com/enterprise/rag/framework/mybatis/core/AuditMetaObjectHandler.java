package com.enterprise.rag.framework.mybatis.core;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;

import java.time.LocalDateTime;

/**
 * 审计字段自动填充器（仿芋道 DefaultDBFieldHandler）。
 * <p>插入时填充 createTime/updateTime/creator/updater/deleted；
 * 更新时填充 updateTime/updater。当前无登录上下文，操作人统一给 0（系统），
 * 后续接入 security starter 后改为从登录态取用户 ID。</p>
 */
public class AuditMetaObjectHandler implements MetaObjectHandler {

    /**
     * 无登录用户时的默认操作人 ID
     */
    private static final Long SYSTEM_USER_ID = 0L;

    @Override
    public void insertFill(MetaObject metaObject) {
        LocalDateTime now = LocalDateTime.now();
        this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
        this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);
        this.strictInsertFill(metaObject, "creator", Long.class, SYSTEM_USER_ID);
        this.strictInsertFill(metaObject, "updater", Long.class, SYSTEM_USER_ID);
        this.strictInsertFill(metaObject, "deleted", Integer.class, 0);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        this.strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
        this.strictUpdateFill(metaObject, "updater", Long.class, SYSTEM_USER_ID);
    }
}
