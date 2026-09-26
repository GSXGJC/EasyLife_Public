package com.gsx.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.stereotype.Repository;

/**
 * 评论点赞表 comment_like 的增删查。
 * target_type：0=一级评论，1=楼中回复；target_id 是被点赞目标的 id。
 * 表上有 UNIQUE KEY uk_user_target，同一人重复赞同一目标会插不进去（抛重复键异常）。
 * 取消点赞就是 DELETE 这一行。
 */
@Mapper
@Repository
public interface CommentLikeMapper {

    @Insert("""
            INSERT INTO easylive.comment_like (user_id, target_type, target_id)
            VALUES (#{userId}, #{targetType}, #{targetId})
            """)
    int insert(@Param("userId") String userId, @Param("targetType") int targetType,
               @Param("targetId") Long targetId);

    /**
     * 取消点赞：删掉这一行。返回 0 = 本来就没点过赞。
     */
    @Delete("""
            DELETE FROM easylive.comment_like
            WHERE user_id = #{userId} AND target_type = #{targetType} AND target_id = #{targetId}
            """)
    int deleteByUserAndTarget(@Param("userId") String userId, @Param("targetType") int targetType,
                              @Param("targetId") Long targetId);

    /**
     * 当前用户是否已赞这个目标（count > 0 就是赞过了）。
     */
    @Select("""
            SELECT COUNT(*) FROM easylive.comment_like
            WHERE user_id = #{userId} AND target_type = #{targetType} AND target_id = #{targetId}
            """)
    int countByUserAndTarget(@Param("userId") String userId, @Param("targetType") int targetType,
                             @Param("targetId") Long targetId);
}
