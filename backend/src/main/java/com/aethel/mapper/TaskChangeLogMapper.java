package com.aethel.mapper;

import com.aethel.entity.TaskChangeLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface TaskChangeLogMapper extends BaseMapper<TaskChangeLog> {

    /** 查询用户最近一段时间内的操作变更记录 */
    @Select("SELECT * FROM task_change_log WHERE user_id = #{userId} " +
            "AND created_at >= #{since} ORDER BY created_at DESC LIMIT #{limit}")
    List<TaskChangeLog> findRecentByUser(@Param("userId") String userId,
                                          @Param("since") LocalDateTime since,
                                          @Param("limit") int limit);
}
