package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 番茄钟运行实体
 *
 * <p>对应数据库 {@code timers} 表，存储当前正在运行或最近运行的番茄钟状态。
 * 一个用户同时只能有一个 running 状态的番茄钟。</p>
 *
 * @author 人员B
 * @since 2026-06-04
 */
@Data
@TableName("timers")
public class Timer {

    /** 番茄钟唯一标识（UUID） */
    @TableId(value = "timer_id", type = IdType.ASSIGN_UUID)
    private String timerId;

    /** 所属用户 ID */
    private String userId;

    /** 关联任务名称 */
    private String taskName;

    /** 关联任务 ID（来自 plan_tasks 或 todos） */
    private String taskId;

    /** 标签（如"英语"、"数学"） */
    private String tag;

    /** 设定时长（分钟），默认 25 */
    private Integer durationMinutes;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 预计结束时间 */
    private LocalDateTime endTime;

    /** 状态：running / paused / completed */
    private String status;

    /** 已用秒数（暂停时记录，用于恢复时重新计算） */
    private Integer elapsedSeconds;

    /** 创建时间 */
    private LocalDateTime createdAt;
}