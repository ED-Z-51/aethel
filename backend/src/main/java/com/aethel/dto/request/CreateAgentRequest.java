package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateAgentRequest {
    @NotBlank(message = "Agent 名称不能为空")
    private String name;

    @NotBlank(message = "角色类型不能为空")
    private String role;

    /** 用户自定义描述（专长、定位、行为指令），选填 */
    private String description;

    private boolean linkedToMainGoal;
}
