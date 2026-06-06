package com.aethel.mapper;

import com.aethel.entity.UserProfile;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 用户画像数据访问层
 *
 * <p>继承 MyBatis Plus 的 {@link BaseMapper}，提供基本 CRUD 操作。
 * 额外提供按用户 ID 查询画像的方法（因 user_id 有 UNIQUE 约束）。</p>
 *
 * @since 2026-06-06
 */
@Mapper
public interface UserProfileMapper extends BaseMapper<UserProfile> {

    /**
     * 根据用户 ID 查询用户画像。
     *
     * @param userId 用户 ID
     * @return 用户画像，不存在时返回 null
     */
    @Select("SELECT * FROM user_profiles WHERE user_id = #{userId} LIMIT 1")
    UserProfile findByUserId(@Param("userId") String userId);
}
