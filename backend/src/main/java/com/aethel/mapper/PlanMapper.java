package com.aethel.mapper;

import com.aethel.entity.Plan;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 规划数据访问层
 *
 * <p>继承 MyBatis Plus 的 {@link BaseMapper}，提供规划表的基本 CRUD 操作。
 * 额外提供按用户和状态查询的方法。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Mapper
public interface PlanMapper extends BaseMapper<Plan> {

    /**
     * 根据用户 ID 和状态查询规划列表。
     *
     * @param userId 用户 ID
     * @param status 规划状态（active / paused / completed）
     * @return 规划列表
     */
    @Select("SELECT * FROM plans WHERE user_id = #{userId} AND status = #{status} ORDER BY created_at DESC")
    List<Plan> findByUserIdAndStatus(@Param("userId") String userId, @Param("status") String status);

    /**
     * 根据用户 ID 查询所有规划（按创建时间倒序）。
     *
     * @param userId 用户 ID
     * @return 规划列表
     */
    @Select("SELECT * FROM plans WHERE user_id = #{userId} ORDER BY created_at DESC")
    List<Plan> findByUserId(@Param("userId") String userId);
}