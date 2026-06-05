package com.aethel.mapper;

import com.aethel.entity.PlanPhase;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 规划阶段数据访问层
 *
 * <p>继承 MyBatis Plus 的 {@link BaseMapper}，提供规划阶段表的基本 CRUD 操作。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Mapper
public interface PlanPhaseMapper extends BaseMapper<PlanPhase> {

    /**
     * 根据规划 ID 查询所有阶段（按起始周数排序）。
     *
     * @param planId 规划 ID
     * @return 阶段列表
     */
    @Select("SELECT * FROM plan_phases WHERE plan_id = #{planId} ORDER BY week_start ASC")
    List<PlanPhase> findByPlanId(String planId);
}