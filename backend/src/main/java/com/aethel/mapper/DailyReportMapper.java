package com.aethel.mapper;

import com.aethel.entity.DailyReport;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 日报数据访问层
 *
 * @since 2026-06-13
 */
@Mapper
public interface DailyReportMapper extends BaseMapper<DailyReport> {

    @Select("SELECT * FROM daily_reports WHERE user_id = #{userId} AND report_date = #{reportDate} ORDER BY created_at DESC LIMIT 1")
    DailyReport findByUserIdAndDate(@Param("userId") String userId,
                                    @Param("reportDate") LocalDate reportDate);

    @Select("SELECT * FROM daily_reports WHERE user_id = #{userId} ORDER BY report_date DESC LIMIT #{limit}")
    List<DailyReport> findRecentByUserId(@Param("userId") String userId,
                                          @Param("limit") int limit);

    /**
     * 使用 REPLACE INTO 实现当日日报的覆盖更新
     * 利用 uk_user_date 唯一约束，存在则替换，不存在则插入
     */
    @Insert("REPLACE INTO daily_reports (report_id, user_id, report_date, content, ai_insight, adjustment_summary, status, created_at) " +
            "VALUES (#{reportId}, #{userId}, #{reportDate}, #{content}, #{aiInsight}, #{adjustmentSummary}, #{status}, #{createdAt})")
    int replaceDailyReport(@Param("reportId") String reportId,
                           @Param("userId") String userId,
                           @Param("reportDate") LocalDate reportDate,
                           @Param("content") String content,
                           @Param("aiInsight") String aiInsight,
                           @Param("adjustmentSummary") String adjustmentSummary,
                           @Param("status") String status,
                           @Param("createdAt") LocalDateTime createdAt);
}
