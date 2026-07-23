package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;

/**
 * 规划任务实体
 *
 * <p>对应数据库 {@code plan_tasks} 表，存储阶段内的具体任务项。
 * 任务可被同步到 Todo 模块供用户执行。</p>
 *
 * <p>v2.2 新增 task_category 字段，将任务分为三类：
 * <ul>
 *   <li>{@code phase_goal} — 阶段目标（展示在我的规划）</li>
 *   <li>{@code daily_recurring} — 每日重复任务（查询时合入日历/Todo）</li>
 *   <li>{@code milestone} — 重要节点（我的规划 + 日历高亮）</li>
 *   <li>{@code weekly} — 周任务（双重身份：进度展示 + 周期执行）</li>
 * </ul>
 * </p>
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

    private String planVersion;

    /** 任务标题 */
    private String title;

    /**
     * 任务类型（已废弃，由 {@link #taskCategory} 替代）。
     * <p>v2.2 之前使用此字段做分类（取值: daily / weekly / milestone / goal），
     * v2.2 之后统一使用 {@code task_category} 字段。
     * 保留此字段用于旧数据兼容，新代码不应读写。</p>
     * @deprecated 改用 {@link #taskCategory}
     */
    @Deprecated
    private String type;

    /** 优先级：P0(必须) / P1(建议) / P2(有余力) */
    private String priority;

    /** 预估耗时（分钟） */
    private Integer estimatedMinutes;

    /** 是否完成 */
    private Boolean completed;

    // ========== v2.2 扩展字段 ==========

    /** 任务分类：phase_goal / daily_recurring / milestone / weekly */
    private String taskCategory;

    /** 里程碑日期（仅 milestone 类型使用） */
    private LocalDate milestoneDate;

    /** 周任务执行日期（如 monday, tuesday, ...） */
    private String weeklySchedule;

    /** 阶段内应完成次数（如 16 次） */
    private Integer weeklyTarget;

    /** 已完成的次数 */
    private Integer weeklyCompleted;

    /** 有效截止日期（NULL=长期有效，有值=该日期后不再展示）。
     *  规划调整时旧任务标记为当天，实现"次日生效"语义。 */
    private LocalDate effectiveEndDate;

    /** 有效起始日期（NULL=立即生效，有值=该日期之前不展示）。
     *  用于日历中创建未来起始日期的任务。 */
    private LocalDate effectiveStartDate;

    // ========== v2.4 重复周期扩展 ==========

    /**
     * 重复周期类型：
     * <ul>
     *   <li>{@code daily} — 每天执行</li>
     *   <li>{@code weekly} — 每周特定日期（由 weeklySchedule 指定）</li>
     *   <li>{@code interval} — 每 N 天执行一次（由 repeatConfig 指定间隔天数）</li>
     *   <li>{@code odd_day} — 单日执行（日期为奇数）</li>
     *   <li>{@code even_day} — 双日执行（日期为偶数）</li>
     *   <li>{@code weekday} — 工作日（周一至周五）</li>
     *   <li>{@code weekend} — 周末（周六、周日）</li>
     *   <li>{@code monthly} — 每月特定日期执行（由 repeatConfig 指定日期）</li>
     *   <li>{@code custom} — 自定义周期（由 repeatConfig 指定 cron 表达式或 JSON 配置）</li>
     * </ul>
     * NULL 或空字符串表示不重复（默认）。
     */
    private String repeatType;

    /**
     * 重复周期配置（JSON 格式，具体含义取决于 repeat_type）：
     * <ul>
     *   <li>{@code interval} — {"interval_days": 3} 每3天一次</li>
     *   <li>{@code monthly} — {"month_day": 15} 每月15号</li>
     *   <li>{@code custom} — {"cron": "0 0 * * 1,3,5"} 或 {"days": [1,3,5]} 周一三五</li>
     *   <li>其他类型可为 NULL 或空字符串</li>
     * </ul>
     */
    private String repeatConfig;
}
