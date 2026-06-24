package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 每日任务完成记录实体
 *
 * <p>对应数据库 {@code task_completions} 表。
 * 记录 daily_recurring / milestone / weekly 任务按天的完成状态。
 * 替代预创建 todo 的方式，实现轻量完成追踪。</p>
 *
 * <p>每条记录唯一约束：(user_id, plan_task_id, completion_date)，同一天同一任务不会重复。</p>
 *
 * @since 2026-06-09
 */
@Data
@TableName("task_completions")
public class TaskCompletion {

    /** 完成记录唯一标识（UUID） */
    @TableId(type = IdType.ASSIGN_UUID)
    private String completionId;

    /** 所属用户 ID */
    private String userId;

    /** 关联的规划任务 ID */
    private String planTaskId;

    private String planId;

    private String planVersion;

    /** 完成日期 */
    private LocalDate completionDate;

    /** 是否完成（默认 true，用于反勾选） */
    private Boolean completed;

    /** 完成时间 */
    private LocalDateTime completedAt;
}
