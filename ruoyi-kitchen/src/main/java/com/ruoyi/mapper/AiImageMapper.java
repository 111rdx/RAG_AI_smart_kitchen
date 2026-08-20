package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.ruoyi.domain.entity.FoodRecognition;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface AiImageMapper extends BaseMapper<FoodRecognition> {

    @Select("""
            <script>
            SELECT f.*, u.nick_name AS userName
            FROM food_recognition f
            LEFT JOIN sys_user u ON f.user_id = u.user_id
            <where>
                <if test="keyword != null and keyword != ''">
                    AND (f.food_name LIKE CONCAT('%', #{keyword}, '%')
                         OR u.nick_name LIKE CONCAT('%', #{keyword}, '%'))
                </if>
                <if test="status != null">
                    AND f.status = #{status}
                </if>
            </where>
            ORDER BY f.create_time DESC
            </script>
            """)
    IPage<Map<String, Object>> selectLogPage(IPage<?> page,
                                              @Param("keyword") String keyword,
                                              @Param("status") Integer status);

    @Select("""
            SELECT f.*, u.nick_name AS userName
            FROM food_recognition f
            LEFT JOIN sys_user u ON f.user_id = u.user_id
            WHERE f.id = #{id}
            """)
    Map<String, Object> selectLogById(@Param("id") Long id);

    @Select("""
            SELECT
                COUNT(*) AS total,
                SUM(CASE WHEN status = 1 THEN 1 ELSE 0 END) AS success,
                SUM(CASE WHEN status = 2 THEN 1 ELSE 0 END) AS failed,
                SUM(CASE WHEN status = 3 THEN 1 ELSE 0 END) AS unrecognized
            FROM food_recognition
            WHERE DATE(create_time) = CURDATE()
            """)
    Map<String, Object> selectTodayStatistics();
}
