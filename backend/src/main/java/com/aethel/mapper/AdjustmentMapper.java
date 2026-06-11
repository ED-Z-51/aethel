package com.aethel.mapper;

import com.aethel.entity.Adjustment;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 规划调整记录数据访问层
 *
 * <p>继承 MyBatis Plus 的 {@link BaseMapper}，提供调整记录表的基本 CRUD 操作。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Mapper
public interface AdjustmentMapper extends BaseMapper<Adjustment> {

    /**
     * 根据规划 ID 查询所有调整记录（按创建时间倒序）。
     *
     * @param planId 规划 ID
     * @return 调整记录列表
     */
    @Select("SELECT * FROM adjustments WHERE plan_id = #{planId} ORDER BY created_at DESC")
    List<Adjustment> findByPlanId(@Param("planId") String planId);

    /**
     * 根据用户 ID 查询最近的调整记录。
     *
     * @param userId 用户 ID
     * @param limit  返回条数
     * @return 调整记录列表
     */
    @Select("SELECT * FROM adjustments WHERE user_id = #{userId} ORDER BY created_at DESC LIMIT #{limit}")
    List<Adjustment> findRecentByUserId(@Param("userId") String userId, @Param("limit") int limit);
}