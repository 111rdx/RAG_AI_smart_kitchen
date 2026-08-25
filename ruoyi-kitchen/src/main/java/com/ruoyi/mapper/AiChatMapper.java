package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.ruoyi.domain.entity.AiChatLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Map;

@Mapper
public interface AiChatMapper extends BaseMapper<AiChatLog> {

    @Select("""
            <script>
            SELECT l.*, u.nick_name AS userName
            FROM ai_chat_log l
            LEFT JOIN sys_user u ON l.user_id = u.user_id
            <where>
                <if test="userId != null">
                    AND l.user_id = #{userId}
                </if>
                <if test="keyword != null and keyword != ''">
                    AND (l.user_message LIKE CONCAT('%', #{keyword}, '%')
                         OR l.ai_response LIKE CONCAT('%', #{keyword}, '%')
                         OR u.nick_name LIKE CONCAT('%', #{keyword}, '%'))
                </if>
                <if test="markStatus != null">
                    AND l.mark_status = #{markStatus}
                </if>
            </where>
            ORDER BY l.create_time DESC
            </script>
            """)
    IPage<Map<String, Object>> selectLogPage(IPage<?> page,
                                              @Param("keyword") String keyword,
                                              @Param("markStatus") Integer markStatus,
                                              @Param("userId") Long userId);

    @Select("""
            SELECT l.*, u.nick_name AS userName
            FROM ai_chat_log l
            LEFT JOIN sys_user u ON l.user_id = u.user_id
            WHERE l.log_id = #{logId}
              AND (#{userId} IS NULL OR l.user_id = #{userId})
            """)
    Map<String, Object> selectLogById(@Param("logId") Long logId,
                                       @Param("userId") Long userId);
}
