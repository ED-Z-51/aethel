package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ChatRequest {

    @NotBlank(message = "消息内容不能为空")
    private String message;

    /** 会话 ID（前端传，用于加载历史消息实现连续对话） */
    private String conversationId;
}