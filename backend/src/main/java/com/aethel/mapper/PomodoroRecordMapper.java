package com.aethel.mapper;

import com.aethel.entity.PomodoroRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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
    @Select("SELECT * FROM pomodoro_records WHERE user_id = #{userId} AND completed_at >= CURRENT_DATE ORDER BY completed_at DESC")
    List<PomodoroRecord> findTodayByUserId(String userId);

    /**
     * 统计用户今日完成番茄钟次数。
     *
     * @param userId 用户 ID
     * @return 完成次数
     */
    @Select("SELECT COUNT(*) FROM pomodoro_records WHERE user_id = #{userId} AND status = 'completed' AND completed_at >= CURRENT_DATE")
    long countTodayCompleted(String userId);

    /**
     * 统计用户今日专注总时长（秒）。
     *
     * @param userId 用户 ID
     * @return 总秒数
     */
    @Select("SELECT COALESCE(SUM(duration_seconds), 0) FROM pomodoro_records WHERE user_id = #{userId} AND status = 'completed' AND completed_at >= CURRENT_DATE")
    long sumTodayDuration(String userId);
}