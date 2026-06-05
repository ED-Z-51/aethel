package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 番茄钟完成记录实体
 *
 * <p>对应数据库 {@code pomodoro_records} 表。
 * 番茄钟完成或中断时插入一条记录，供统计模块和看板使用。</p>
 *
 * @author 人员B
 * @since 2026-06-04
 */
@Data
@TableName("pomodoro_records")
public class PomodoroRecord {

    /** 记录唯一标识（UUID） */
    @TableId(type = IdType.ASSIGN_UUID)
    private String recordId;

    /** 所属用户 ID */
    private String userId;

    /** 来源番茄钟 ID */
    private String timerId;

    /** 任务名称 */
    private String taskName;

    /** 关联任务 ID */
    private String taskId;

    /** 标签 */
    private String tag;

    /** 实际专注时长（秒） */
    private Integer durationSeconds;

    /** 状态：completed / interrupted */
    private String status;

    /** 完成时间 */
    private LocalDateTime completedAt;
}