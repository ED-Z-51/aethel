package com.aethel.mapper;

import com.aethel.entity.UserApiKey;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserApiKeyMapper extends BaseMapper<UserApiKey> {
    @Select("SELECT * FROM user_api_keys WHERE user_id = #{userId} AND is_active = TRUE")
    UserApiKey findActiveByUserId(String userId);

    @Select("SELECT * FROM user_api_keys WHERE user_id = #{userId} LIMIT 1")
    UserApiKey findByUserId(String userId);
}
