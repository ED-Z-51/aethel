package com.aethel.mapper;

import com.aethel.entity.PomodoroRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 番茄钟完成记录数据访问层
 *
 * <p>继承 MyBatis Plus 的 {@link BaseMapper}，提供基本 CRUD 操作。
 * 额外提供按用户和时间范围查询记录的方法，供统计模块使用。</p>
 *
 * @author 人员B
 * @since 2026-06-04
 */
@Mapper
public interface PomodoroRecordMapper extends BaseMapper<PomodoroRecord> {

    /**
     * 查询用户某段时间内的番茄钟记录。
     *
     * @param userId    用户 ID
     * @param startDate 开始时间
     * @param endDate   结束时间
     * @return 记录列表
     */
    @Select("SELECT * FROM pomodoro_records WHERE user_id = #{userId} AND completed_at >= #{startDate} AND completed_at < #{endDate} ORDER BY completed_at DESC")
    List<PomodoroRecord> findByUserIdAndDateRange(@Param("userId") String userId,
                                                   @Param("startDate") LocalDateTime startDate,
                                                   @Param("endDate") LocalDateTime endDate);

    /**
     * 查询用户今日番茄钟记录。
     *
     * @param userId 用户 ID
     * @return 记录列表
     */
    @Select("SELECT * FROM pomodoro_records WHERE user_id = #{userId} AND completed_at >= #{startDate} AND completed_at < #{endDate} ORDER BY completed_at DESC")
    List<PomodoroRecord> findTodayByUserId(@Param("userId") String userId,
                                           @Param("startDate") LocalDateTime startDate,
                                           @Param("endDate") LocalDateTime endDate);

    /**
     * 统计用户今日完成番茄钟次数。
     *
     * @param userId 用户 ID
     * @return 完成次数
     */
    @Select("SELECT COUNT(*) FROM pomodoro_records WHERE user_id = #{userId} AND status = 'completed' AND completed_at >= #{startDate} AND completed_at < #{endDate}")
    long countTodayCompleted(@Param("userId") String userId,
                             @Param("startDate") LocalDateTime startDate,
                             @Param("endDate") LocalDateTime endDate);

    /**
     * 按任务 ID 和日期查询最早一条番茄钟的完成时间（用于判断番茄钟是否在任务勾选之前）。
     */
    @Select("SELECT MIN(completed_at) FROM pomodoro_records " +
            "WHERE user_id = #{userId} AND task_id = #{taskId} AND status = 'completed' " +
            "AND completed_at >= #{date} AND completed_at < #{date} + INTERVAL 1 DAY")
    java.time.LocalDateTime findFirstPomodoroByTaskAndDate(@Param("userId") String userId,
                                                           @Param("taskId") String taskId,
                                                           @Param("date") LocalDate date);

    /**
     * 按任务 ID 和日期查询番茄钟记录（用于实际执行时间计算）。
     */
    @Select("SELECT COALESCE(SUM(duration_seconds), 0) FROM pomodoro_records " +
            "WHERE user_id = #{userId} AND task_id = #{taskId} AND status = 'completed' " +
            "AND completed_at >= #{date} AND completed_at < #{date} + INTERVAL 1 DAY")
    long sumDurationByTaskAndDate(@Param("userId") String userId,
                                   @Param("taskId") String taskId,
                                   @Param("date") LocalDate date);

    /**
     * 统计用户今日专注总时长（秒）。
     *
     * @param userId 用户 ID
     * @return 总秒数
     */
    @Select("SELECT COALESCE(SUM(duration_seconds), 0) FROM pomodoro_records WHERE user_id = #{userId} AND status = 'completed' AND completed_at >= #{startDate} AND completed_at < #{endDate}")
    long sumTodayDuration(@Param("userId") String userId,
                         @Param("startDate") LocalDateTime startDate,
                         @Param("endDate") LocalDateTime endDate);

    /**
     * 按日期分组统计每日番茄钟数和完成率。
     *
     * @param userId    用户 ID
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @return 统计结果列表（每组包含 date, count, total_seconds）
     */
    @Select("SELECT DATE(completed_at) as date, COUNT(*) as count, COALESCE(SUM(duration_seconds), 0) as total_seconds " +
            "FROM pomodoro_records WHERE user_id = #{userId} AND status = 'completed' " +
            "AND completed_at >= #{startDate} AND completed_at < #{endDate} " +
            "GROUP BY DATE(completed_at) ORDER BY DATE(completed_at)")
    List<DailyStats> getDailyStats(@Param("userId") String userId,
                                    @Param("startDate") LocalDateTime startDate,
                                    @Param("endDate") LocalDateTime endDate);

    /**
     * 统计用户所有完成记录中连续打卡的最大天数。
     * <p>使用 DISTINCT 子查询避免 ONLY_FULL_GROUP_BY 与窗口函数的冲突。</p>
     *
     * @param userId 用户 ID
     * @return 最大连续天数
     */
    @Select("SELECT COALESCE(MAX(streak), 0) FROM (" +
            "  SELECT COUNT(*) as streak FROM (" +
            "    SELECT d, d - ROW_NUMBER() OVER (ORDER BY d) as grp" +
            "    FROM (" +
            "      SELECT DISTINCT DATE(completed_at) as d" +
            "      FROM pomodoro_records WHERE user_id = #{userId} AND status = 'completed'" +
            "    ) distinct_dates" +
            "  ) sub GROUP BY grp" +
            ") streak_sub")
    long getLongestStreak(String userId);

    /**
     * 统计各标签的番茄钟分布。
     *
     * @param userId    用户 ID
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @return 标签统计列表
     */
    @Select("SELECT tag, COUNT(*) as count FROM pomodoro_records " +
            "WHERE user_id = #{userId} AND status = 'completed' AND tag IS NOT NULL " +
            "AND completed_at >= #{startDate} AND completed_at < #{endDate} " +
            "GROUP BY tag ORDER BY count DESC")
    List<TagStat> getTagDistribution(@Param("userId") String userId,
                                      @Param("startDate") LocalDateTime startDate,
                                      @Param("endDate") LocalDateTime endDate);

    // ========== 统计查询结果内嵌类 ==========

    /**
     * 每日统计：日期、完成数、总时长
     */
    public static class DailyStats {
        public LocalDate date;
        public long count;
        public long totalSeconds;

        public LocalDate getDate() { return date; }
        public void setDate(LocalDate date) { this.date = date; }
        public long getCount() { return count; }
        public void setCount(long count) { this.count = count; }
        public long getTotalSeconds() { return totalSeconds; }
        public void setTotalSeconds(long totalSeconds) { this.totalSeconds = totalSeconds; }
    }

    /**
     * 标签统计：标签名、出现次数
     */
    public static class TagStat {
        public String tag;
        public long count;

        public String getTag() { return tag; }
        public void setTag(String tag) { this.tag = tag; }
        public long getCount() { return count; }
        public void setCount(long count) { this.count = count; }
    }
}