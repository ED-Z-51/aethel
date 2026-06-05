package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 规划任务实体
 *
 * <p>对应数据库 {@code plan_tasks} 表，存储阶段内的具体任务项。
 * 任务可被同步到 Todo 模块供用户执行。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Data
@TableName("plan_tasks")
public class PlanTask {

    /** 任务唯一标识（UUID） */
    @TableId(type = IdType.ASSIGN_UUID)
    private String taskId;

    /** 所属阶段 ID */
    private String phaseId;

    /** 所属规划 ID */
    private String planId;

    /** 任务标题 */
    private String title;

    /** 任务类型：daily(每日) / weekly(每周) / milestone(里程碑) */
    private String type;

    /** 优先级：P0(必须) / P1(建议) / P2(有余力) */
    private String priority;

    /** 预估耗时（分钟） */
    private Integer estimatedMinutes;

    /** 是否完成 */
    private Boolean completed;
}