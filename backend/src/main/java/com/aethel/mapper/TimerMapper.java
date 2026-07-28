package com.aethel.mapper;

import com.aethel.entity.Timer;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 番茄钟数据访问层
 *
 * <p>继承 MyBatis Plus 的 {@link BaseMapper}，提供基本 CRUD 操作。
 * 额外提供查询运行中番茄钟和清理过期记录的方法。</p>
 *
 * @author 人员B
 * @since 2026-06-04
 */
@Mapper
public interface TimerMapper extends BaseMapper<Timer> {

    /**
     * 查询当前用户运行中的番茄钟。
     *
     * @param userId 用户 ID
     * @return 运行中的番茄钟，不存在返回 null
     */
    @Select("SELECT * FROM timers WHERE user_id = #{userId} AND status IN ('running', 'paused') ORDER BY created_at DESC LIMIT 1")
    Timer findActiveByUserId(String userId);

    /**
     * 将所有运行中超时的番茄钟标记为 completed。
     * 防止服务器重启或异常导致番茄钟卡在 running 状态。
     *
     * @param userId 用户 ID
     */
    @Update("UPDATE timers SET status = 'completed', elapsed_seconds = duration_minutes * 60 WHERE user_id = #{userId} AND status = 'running' AND end_time < NOW()")
    void expireOvertimeTimers(String userId);

    /**
     * 查找所有超时的 running 番茄钟（在自动完成前先找出它们，确保 pomodoro_records 有记录）。
     * 用于解决浏览器息屏/切换应用导致前端无法调用 complete 接口的问题。
     */
    @Select("SELECT * FROM timers WHERE user_id = #{userId} AND status = 'running' AND end_time < NOW()")
    List<Timer> findExpiredTimers(String userId);
}