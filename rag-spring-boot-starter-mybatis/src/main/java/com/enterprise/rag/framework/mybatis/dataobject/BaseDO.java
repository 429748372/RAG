package com.enterprise.rag.framework.mybatis.dataobject;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 基础实体（仿芋道 BaseDO）。
 * <p>统一承载审计字段与逻辑删除标记，所有 DO 继承它即可获得自动填充能力。
 * 字段命名与项目既有实体（create_time/update_time/deleted）保持一致，
 * 方便存量实体后续平滑改造。</p>
 */
@Data
public abstract class BaseDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 创建时间：插入时自动填充
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间：插入和更新时自动填充
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 创建者 ID（暂无登录上下文时由填充器给默认值 0）
     */
    @TableField(fill = FieldFill.INSERT)
    private Long creator;

    /**
     * 更新者 ID
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updater;

    /**
     * 逻辑删除：0 未删除，1 已删除（@TableLogic 自动改写查询）
     */
    @TableLogic
    @TableField(fill = FieldFill.INSERT)
    private Integer deleted;
}
