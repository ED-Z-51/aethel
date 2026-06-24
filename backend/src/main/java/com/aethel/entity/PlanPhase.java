package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;

/**
 * 规划阶段实体
 *
 * <p>对应数据库 {@code plan_phases} 表，存储规划分解后的各个阶段。
 * 每个阶段有起止周数、时间范围和进度信息。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Data
@TableName("plan_phases")
public class PlanPhase {

    /** 阶段唯一标识（UUID） */
    @TableId(type = IdType.ASSIGN_UUID)
    private String phaseId;

    /** 所属规划 ID */
    private String planId;

    private String planVersion;

    /** 阶段名称（如"第一阶段：基础夯实"） */
    private String name;

    /** 阶段描述 */
    private String description;

    /** 起始周数 */
    private Integer weekStart;

    /** 结束周数 */
    private Integer weekEnd;

    /** 实际开始日期 */
    private LocalDate startDate;

    /** 实际结束日期 */
    private LocalDate endDate;

    /** 进度（0-1.000） */
    private java.math.BigDecimal progress;

    /** 本阶段每日可用小时数（NULL 表示沿用规划的全局默认值） */
    private java.math.BigDecimal dailyHours;

    /** 手动状态覆盖（completed / active / pending，为空时由系统自动判定） */
    private String status;
}
