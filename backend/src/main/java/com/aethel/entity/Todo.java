package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 待办事项实体
 *
 * <p>对应数据库 {@code todos} 表。可从规划自动同步（source=planning）
 * 或手动添加（source=manual）。</p>
 *
 * @author 人员B
 * @since 2026-06-04
 */
@Data
@TableName("todos")
public class Todo {

    /** 待办唯一标识（UUID） */
    @TableId(type = IdType.ASSIGN_UUID)
    private String todoId;

    /** 所属用户 ID */
    private String userId;

    /** 任务标题 */
    private String title;

    /** 优先级：P0（必须）/ P1（建议）/ P2（有余力） */
    private String priority;

    /** 所属阶段名称 */
    private String stage;

    /** 来源：planning（规划同步）/ manual（手动添加） */
    private String source;

    /** 关联的规划任务 ID */
    private String planTaskId;

    /** 状态：pending / completed */
    private String status;

    /** 截止日期 */
    private LocalDate dueDate;

    /** 起始日期（与 dueDate 配合支持连续多天任务，NULL 则与 dueDate 相同） */
    private LocalDate startDate;

    /** 预计时长（分钟），0 表示未设置 */
    private Integer estimatedMinutes;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 完成时间 */
    private LocalDateTime completedAt;
}