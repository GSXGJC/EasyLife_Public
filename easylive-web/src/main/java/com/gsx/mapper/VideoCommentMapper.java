package com.gsx.mapper;

import com.gsx.business.Comment.vo.CommentVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 一级评论表 video_comment 的增删改查。
 * 无物理外键（延续项目风格），关联 user_info / video_comment_reply 全靠 JOIN 和字段名。
 */
@Mapper
@Repository
public interface VideoCommentMapper {

    /**
     * 插一条一级评论。like_count/status/create_time 靠 DB 默认值兜底。
     */
    @Insert("""
            INSERT INTO easylive.video_comment (video_id, user_id, content)
            VALUES (#{videoId}, #{userId}, #{content})
            """)
    int insert(@Param("videoId") Long videoId, @Param("userId") String userId,
               @Param("content") String content);

    /**
     * 分页查某视频的一级评论，LEFT JOIN user_info 拿评论人昵称/头像。
     * 两个子查询：liked = 当前用户是否赞过；reply_count = 该楼回复数。
     * 匿名时 #{userId} 是 null，liked 子查询恒 0。
     */
    @Select("""
            SELECT c.*, u.nick_name, u.avatar,
                   (SELECT COUNT(*) FROM easylive.comment_like cl
                    WHERE cl.target_type = 0 AND cl.target_id = c.id AND cl.user_id = #{userId}) > 0 AS liked,
                   (SELECT COUNT(*) FROM easylive.video_comment_reply r
                    WHERE r.root_comment_id = c.id AND r.status = 0) AS reply_count
            FROM easylive.video_comment c
            LEFT JOIN easylive.user_info u ON c.user_id = u.user_id
            WHERE c.video_id = #{videoId} AND c.status = 0
            ORDER BY c.create_time DESC
            LIMIT #{offset}, #{pageSize}
            """)
    List<CommentVO> selectListByVideo(@Param("videoId") Long videoId,
                                      @Param("userId") String userId,
                                      @Param("offset") int offset,
                                      @Param("pageSize") int pageSize);

    /** 某视频的一级评论总数（分页用）。 */
    @Select("SELECT COUNT(*) FROM easylive.video_comment WHERE video_id = #{videoId} AND status = 0")
    long countByVideo(@Param("videoId") Long videoId);

    /**
     * 查评论所属的视频 id。返回 null 表示评论不存在或已删除。
     * 发回复时靠它拿到 video_id 去自增 video_info.comment_count。
     */
    @Select("SELECT video_id FROM easylive.video_comment WHERE id = #{id} AND status = 0")
    Long selectVideoIdById(@Param("id") Long id);

    @Update("UPDATE easylive.video_comment SET like_count = like_count + 1 WHERE id = #{id}")
    int increaseLikeCount(@Param("id") Long id);

    @Update("UPDATE easylive.video_comment SET like_count = IF(like_count > 0, like_count - 1, 0) WHERE id = #{id}")
    int decreaseLikeCount(@Param("id") Long id);
}
