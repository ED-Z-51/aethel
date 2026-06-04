package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户实体
 *
 * <p>对应数据库 {@code users} 表，存储用户账号信息。
 * 由人员A维护，人员B的番茄钟、Todo 等模块通过 {@code user_id} 外键引用。</p>
 *
 * @author 人员A
 * @since 2026-06-04
 */
@Data
@TableName("users")
public class User {
    /** 用户唯一标识（UUID） */
    @TableId(type = IdType.ASSIGN_UUID)
    private String userId;

    /** 用户名（唯一） */
    private String username;

    /** 密码（BCrypt 加密存储） */
    private String password;

    /** 邮箱（选填） */
    private String email;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}