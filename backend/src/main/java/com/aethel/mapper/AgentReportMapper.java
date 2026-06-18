package com.aethel.mapper;

import com.aethel.entity.AgentReport;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * Agent 简报数据访问层
 *
 * @since 2026-06-06
 */
@Mapper
public interface AgentReportMapper extends BaseMapper<AgentReport> {

    @Select("SELECT * FROM agent_reports WHERE agent_id = #{agentId} ORDER BY created_at DESC")
    List<AgentReport> findByAgentId(@Param("agentId") String agentId);

    @Select("SELECT * FROM agent_reports WHERE user_id = #{userId} AND status = #{status} ORDER BY created_at DESC")
    List<AgentReport> findByUserIdAndStatus(@Param("userId") String userId, @Param("status") String status);

    @Select("SELECT * FROM agent_reports WHERE user_id = #{userId} ORDER BY created_at DESC LIMIT #{limit}")
    List<AgentReport> findRecentByUserId(@Param("userId") String userId, @Param("limit") int limit);

    @Select("SELECT * FROM agent_reports WHERE agent_id = #{agentId} ORDER BY created_at DESC LIMIT 1")
    AgentReport findLatestByAgentId(@Param("agentId") String agentId);

    @org.apache.ibatis.annotations.Delete("DELETE FROM agent_reports WHERE agent_id = #{agentId}")
    int deleteByAgentId(@Param("agentId") String agentId);
}