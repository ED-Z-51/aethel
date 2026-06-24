package com.aethel.mapper;

import com.aethel.entity.PlanTask;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 规划任务数据访问层
 *
 * <p>继承 MyBatis Plus 的 {@link BaseMapper}，提供规划任务表的基本 CRUD 操作。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Mapper
public interface PlanTaskMapper extends BaseMapper<PlanTask> {

    /**
     * 根据规划 ID 查询所有任务。
     *
     * @param planId 规划 ID
     * @return 任务列表
     */
    @Select("SELECT * FROM plan_tasks WHERE plan_id = #{planId} ORDER BY priority ASC")
    List<PlanTask> findByPlanId(@Param("planId") String planId);

    /**
     * 根据阶段 ID 查询所有任务。
     *
     * @param phaseId 阶段 ID
     * @return 任务列表
     */
    @Select("SELECT * FROM plan_tasks WHERE phase_id = #{phaseId} ORDER BY priority ASC")
    List<PlanTask> findByPhaseId(@Param("phaseId") String phaseId);

    /**
     * 按阶段 ID + 任务分类查询（v2.2）。
     *
     * @param phaseId      阶段 ID
     * @param taskCategory 任务分类（phase_goal / daily_recurring / milestone / weekly）
     * @return 任务列表
     */
    @Select("SELECT * FROM plan_tasks WHERE phase_id = #{phaseId} AND task_category = #{taskCategory} ORDER BY priority ASC")
    List<PlanTask> findByPhaseIdAndCategory(@Param("phaseId") String phaseId, @Param("taskCategory") String taskCategory);
}