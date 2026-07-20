package com.aethel.mapper;

import com.aethel.entity.ConversationSummary;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 对话摘要数据访问层
 *
 * <p>继承 MyBatis Plus 的 {@link BaseMapper}，提供摘要表的基本 CRUD 操作。</p>
 *
 * @since 2026-07-20
 */
@Mapper
public interface ConversationSummaryMapper extends BaseMapper<ConversationSummary> {

    /**
     * 查询某个会话的所有摘要，按轮次正序。
     */
    @Select("SELECT * FROM conversation_summaries WHERE conversation_id = #{conversationId} ORDER BY start_round ASC")
    List<ConversationSummary> findByConversationId(@Param("conversationId") String conversationId);

    /**
     * 查询某个会话的最新归档摘要（level=2）。
     */
    @Select("SELECT * FROM conversation_summaries WHERE conversation_id = #{conversationId} AND summary_level = 2 ORDER BY end_round DESC LIMIT 1")
    ConversationSummary findLatestArchive(@Param("conversationId") String conversationId);

    /**
     * 查询某个会话的细粒度摘要（level=1），按轮次倒序取前 N 条。
     */
    @Select("SELECT * FROM conversation_summaries WHERE conversation_id = #{conversationId} AND summary_level = 1 ORDER BY end_round DESC LIMIT #{limit}")
    List<ConversationSummary> findRecentFineGrained(@Param("conversationId") String conversationId, @Param("limit") int limit);
}