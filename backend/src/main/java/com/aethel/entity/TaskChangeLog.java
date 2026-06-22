package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("task_change_log")
public class TaskChangeLog {

    @TableId(type = IdType.ASSIGN_UUID)
    private String logId;

    private String userId;
    private String targetType;
    private String targetId;
    private String planId;
    private String planVersion;
    private String action;
    private String changes;
    private String summary;
    private String source;
    private LocalDateTime createdAt;
}
