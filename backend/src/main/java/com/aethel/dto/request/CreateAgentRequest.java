package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateAgentRequest {
    @NotBlank(message = "Agent 名称不能为空")
    private String name;

    @NotBlank(message = "角色类型不能为空")
    private String role;

    private boolean linkedToMainGoal;
}
