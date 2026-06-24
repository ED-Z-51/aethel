package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("user_api_keys")
public class UserApiKey {
    @TableId(value = "key_id", type = IdType.ASSIGN_UUID)
    private String keyId;
    private String userId;
    private String provider;
    private String apiKey;
    private String model;
    private String apiUrl;
    private Boolean isActive;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
