package com.aethel.dto.request;

import lombok.Data;

/**
 * 开始番茄钟请求体
 *
 * <p>用户开始一个新的番茄钟计时时提交的参数。</p>
 *
 * @author 人员B
 * @since 2026-06-04
 */
@Data
public class StartTimerRequest {

    /** 任务名称（选填） */
    private String taskName;

    /** 关联的任务 ID（选填，来自 plan_tasks 或 todos） */
    private String taskId;

    /** 时长（分钟），默认 25 */
    private Integer durationMinutes;

    /** 标签（选填，如"英语"、"数学"） */
    private String tag;

    /** 来源：planning（规划同步）/ manual（手动），默认 manual */
    private String source;
}