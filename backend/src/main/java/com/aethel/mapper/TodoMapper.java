package com.aethel.mapper;

import com.aethel.entity.Todo;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/**
 * 待办事项数据访问层
 *
 * <p>继承 MyBatis Plus 的 {@link BaseMapper}，提供基本 CRUD 操作。
 * 额外提供按状态、来源、日期筛选查询，以及每日汇总方法。</p>
 *
 * @author 人员B
 * @since 2026-06-04
 */
@Mapper
public interface TodoMapper extends BaseMapper<Todo> {

    /**
     * 按条件查询待办列表。
     *
     * @param userId 用户 ID
     * @param status 状态过滤（pending/completed/all）
     * @param source 来源过滤（planning/manual/all）
     * @param date   日期过滤（YYYY-MM-DD，null 不过滤）
     * @return 待办列表
     */
    @Select("<script>" +
            "SELECT * FROM todos WHERE user_id = #{userId}" +
            "<if test='status != null and status != \"all\"'> AND status = #{status}</if>" +
            "<if test='source != null and source != \"all\"'> AND source = #{source}</if>" +
            "<if test='date != null'> AND (" +
            "  due_date = #{date}" +
            "  OR (start_date IS NOT NULL AND start_date &lt;= #{date} AND due_date &gt;= #{date})" +
            ")</if>" +
            " ORDER BY " +
            "  CASE priority WHEN 'P0' THEN 0 WHEN 'P1' THEN 1 ELSE 2 END, " +
            "  created_at DESC" +
            "</script>")
    List<Todo> findByFilters(@Param("userId") String userId,
                              @Param("status") String status,
                              @Param("source") String source,
                              @Param("date") LocalDate date);

    /**
     * 按日期范围查询用户的待办事项（含标题和完成状态）。
     *
     * @param userId    用户 ID
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @return 待办事项列表
     */
    @Select("SELECT * FROM todos WHERE user_id = #{userId} " +
            "AND due_date >= #{startDate} AND due_date <= #{endDate} " +
            "ORDER BY due_date, " +
            "  CASE priority WHEN 'P0' THEN 0 WHEN 'P1' THEN 1 ELSE 2 END")
    List<Todo> findByUserIdAndDueDateBetween(@Param("userId") String userId,
                                              @Param("startDate") LocalDate startDate,
                                              @Param("endDate") LocalDate endDate);

    /**
     * 查询某日期范围内所有待办（含已完成，用于跨周期对比）。
     */
    @Select("SELECT * FROM todos WHERE user_id = #{userId} " +
            "AND due_date >= #{startDate} AND due_date <= #{endDate} " +
            "ORDER BY due_date")
    List<Todo> findAllByDateRange(@Param("userId") String userId,
                                   @Param("startDate") LocalDate startDate,
                                   @Param("endDate") LocalDate endDate);

    /**
     * 获取每日任务完成汇总。
     *
     * @param userId    用户 ID
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @return 每日汇总列表
     */
    @Select("SELECT due_date as d, " +
            "  COUNT(*) as total, " +
            "  SUM(CASE WHEN status = 'completed' THEN 1 ELSE 0 END) as completed " +
            "FROM todos WHERE user_id = #{userId} " +
            "AND due_date >= #{startDate} AND due_date <= #{endDate} " +
            "GROUP BY due_date ORDER BY due_date")
    List<DailyTodoSummary> getDailySummary(@Param("userId") String userId,
                                            @Param("startDate") LocalDate startDate,
                                            @Param("endDate") LocalDate endDate);

    /**
     * 每日任务汇总结果
     */
    public static class DailyTodoSummary {
        public LocalDate d;
        public long total;
        public long completed;

        public LocalDate getD() { return d; }
        public void setD(LocalDate d) { this.d = d; }
        public long getTotal() { return total; }
        public void setTotal(long total) { this.total = total; }
        public long getCompleted() { return completed; }
        public void setCompleted(long completed) { this.completed = completed; }
    }
}