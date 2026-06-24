package com.aethel.mapper;

import com.aethel.entity.TaskCompletion;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/**
 * 每日任务完成记录数据访问层
 *
 * <p>继承 MyBatis Plus 的 {@link BaseMapper}，提供基本 CRUD 操作。
 * 额外提供按用户+日期、按用户+日期范围查询方法。</p>
 *
 * @since 2026-06-09
 */
@Mapper
public interface TaskCompletionMapper extends BaseMapper<TaskCompletion> {

    @Select("SELECT * FROM task_completions WHERE user_id = #{userId} AND completion_date = #{date}")
    List<TaskCompletion> findByUserIdAndDate(@Param("userId") String userId,
                                              @Param("date") LocalDate date);

    @Select("SELECT * FROM task_completions WHERE user_id = #{userId} AND plan_task_id = #{planTaskId} AND completion_date = #{date} LIMIT 1")
    TaskCompletion findByUserAndTaskAndDate(@Param("userId") String userId,
                                             @Param("planTaskId") String planTaskId,
                                             @Param("date") LocalDate date);

    @Select("SELECT * FROM task_completions WHERE user_id = #{userId} " +
            "AND completion_date >= #{startDate} AND completion_date <= #{endDate} " +
            "ORDER BY completion_date, completed_at")
    List<TaskCompletion> findByUserIdAndDateRange(@Param("userId") String userId,
                                                   @Param("startDate") LocalDate startDate,
                                                   @Param("endDate") LocalDate endDate);

    @Select("SELECT COUNT(*) FROM task_completions " +
            "WHERE user_id = #{userId} AND plan_task_id = #{planTaskId} AND completion_date = #{date} AND completed = TRUE")
    int countCompletedByUserAndTaskAndDate(@Param("userId") String userId,
                                            @Param("planTaskId") String planTaskId,
                                            @Param("date") LocalDate date);

    /** Fix 3: 检查是否有忽略记录（无需区分 completed 状态） */
    @Select("SELECT COUNT(*) FROM task_completions " +
            "WHERE user_id = #{userId} AND plan_task_id = #{planTaskId} AND completion_date = #{date}")
    int countAnyByUserAndTaskAndDate(@Param("userId") String userId,
                                      @Param("planTaskId") String planTaskId,
                                      @Param("date") LocalDate date);

    /** Fix 3: 统计 ignored（completed=false）记录数 */
    @Select("SELECT COUNT(*) FROM task_completions " +
            "WHERE user_id = #{userId} AND plan_task_id = #{planTaskId} AND completion_date = #{date} AND completed = FALSE")
    int countIgnoredByUserAndTaskAndDate(@Param("userId") String userId,
                                          @Param("planTaskId") String planTaskId,
                                          @Param("date") LocalDate date);

    /** Fix 3: 删除 ignored（completed=false）记录 */
    @Delete("DELETE FROM task_completions WHERE user_id = #{userId} AND plan_task_id = #{planTaskId} AND completion_date = #{date} AND completed = FALSE")
    void deleteIgnoredByUserAndTaskAndDate(@Param("userId") String userId,
                                            @Param("planTaskId") String planTaskId,
                                            @Param("date") LocalDate date);

    @Delete("DELETE FROM task_completions WHERE user_id = #{userId} AND plan_task_id = #{planTaskId} AND completion_date = #{date}")
    void deleteByUserAndTaskAndDate(@Param("userId") String userId,
                                     @Param("planTaskId") String planTaskId,
                                     @Param("date") LocalDate date);
}
