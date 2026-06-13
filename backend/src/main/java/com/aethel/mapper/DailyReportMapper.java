package com.aethel.mapper;

import com.aethel.entity.DailyReport;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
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
}
