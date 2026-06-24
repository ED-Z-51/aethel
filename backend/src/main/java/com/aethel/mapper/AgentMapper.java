package com.aethel.mapper;

import com.aethel.entity.Agent;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 定制 Agent 数据访问层
 *
 * <p>继承 MyBatis Plus 的 {@link BaseMapper}，提供 Agent 表的基本 CRUD 操作。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Mapper
public interface AgentMapper extends BaseMapper<Agent> {

    /**
     * 根据用户 ID 查询所有 Agent（按创建时间倒序）。
     *
     * @param userId 用户 ID
     * @return Agent 列表
     */
    @Select("SELECT * FROM agents WHERE user_id = #{userId} ORDER BY created_at DESC")
    List<Agent> findByUserId(String userId);

    /**
     * 查询关联主规划的所有 Agent。
     */
    @Select("SELECT * FROM agents WHERE user_id = #{userId} AND linked_to_main_goal = 1 ORDER BY created_at DESC")
    List<Agent> findLinkedByUserId(@Param("userId") String userId);
}