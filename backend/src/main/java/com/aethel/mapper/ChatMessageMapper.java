package com.aethel.mapper;

import com.aethel.entity.ChatMessage;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 对话消息数据访问层
 *
 * <p>继承 MyBatis Plus 的 {@link BaseMapper}，提供消息表的基本 CRUD 操作。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Mapper
public interface ChatMessageMapper extends BaseMapper<ChatMessage> {

    /**
     * 查询用户最近的会话列表（每个会话取最新一条消息的时间）。
     *
     * @param userId 用户 ID
     * @param limit  返回的会话数量
     * @return 会话 ID 列表
     */
    @Select("SELECT conversation_id FROM chat_messages WHERE user_id = #{userId} GROUP BY conversation_id ORDER BY MAX(created_at) DESC LIMIT #{limit}")
    List<String> findRecentConversations(@Param("userId") String userId, @Param("limit") int limit);

    /**
     * 查询指定会话的所有消息（按创建时间正序）。
     *
     * @param conversationId 会话 ID
     * @return 消息列表
     */
    @Select("SELECT * FROM chat_messages WHERE conversation_id = #{conversationId} ORDER BY created_at ASC")
    List<ChatMessage> findByConversationId(@Param("conversationId") String conversationId, @Param("userId") String userId);

    @Select("SELECT * FROM chat_messages WHERE conversation_id LIKE CONCAT(#{prefix}, '%') AND user_id = #{userId} ORDER BY created_at ASC LIMIT #{limit}")
    List<ChatMessage> findByConversationPrefix(@Param("prefix") String prefix, @Param("userId") String userId, @Param("limit") int limit);
}