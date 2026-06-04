package com.aethel.mapper;

import com.aethel.entity.User;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 用户数据访问层
 *
 * <p>继承 MyBatis Plus 的 {@link BaseMapper}，提供基本的 CRUD 操作。
 * 额外提供根据用户名查询的方法用于登录校验。</p>
 *
 * @author 人员A
 * @since 2026-06-04
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {

    /**
     * 根据用户名查找用户。
     *
     * @param username 用户名
     * @return User 实体，不存在返回 null
     */
    @Select("SELECT * FROM users WHERE username = #{username}")
    User findByUsername(String username);
}