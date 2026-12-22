package com.gsx.mapper;

import com.gsx.business.Comment.vo.ReplyVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 楼中回复表 video_comment_reply 的增删改查。
 * reply_to_id = -1 表示直接回复楼主，否则是被回复的那条回复的 id（同一楼内）。
 */
@Mapper
@Repository
public interface VideoCommentReplyMapper {

    /**
     * 插一条回复。like_count/status/create_time 靠 DB 默认值兜底。
     */
    @Insert("""
            INSERT INTO easylive.video_comment_reply (root_comment_id, reply_to_id, user_id, content)
            VALUES (#{rootCommentId}, #{replyToId}, #{userId}, #{content})
            """)
    int insert(@Param("rootCommentId") Long rootCommentId, @Param("replyToId") Long replyToId,
               @Param("userId") String userId, @Param("content") String content);

    /**
     * 分页查某楼的回复（按时间正序，会话从上往下读）。
     * - 回复人昵称/头像 JOIN user_info；
     * - 被回复对象昵称：reply_to_id=-1 时取楼主昵称，否则取被回复回复作者的昵称；
     * - liked 子查询判断当前用户是否赞过（匿名恒 0）。
     */
    @Select("""
            SELECT r.*, u.nick_name, u.avatar,
                   CASE WHEN r.reply_to_id = -1 THEN root_user.nick_name ELSE target_user.nick_name END AS reply_to_nick_name,
                   (SELECT COUNT(*) FROM easylive.comment_like cl
                    WHERE cl.target_type = 1 AND cl.target_id = r.id AND cl.user_id = #{userId}) > 0 AS liked
            FROM easylive.video_comment_reply r
            JOIN easylive.user_info u ON r.user_id = u.user_id
            JOIN easylive.video_comment root ON r.root_comment_id = root.id
            JOIN easylive.user_info root_user ON root.user_id = root_user.user_id
            LEFT JOIN easylive.video_comment_reply target ON r.reply_to_id = target.id
            LEFT JOIN easylive.user_info target_user ON target.user_id = target_user.user_id
            WHERE r.root_comment_id = #{rootCommentId} AND r.status = 0
            ORDER BY r.create_time ASC
            LIMIT #{offset}, #{pageSize}
            """)
    List<ReplyVO> selectListByRoot(@Param("rootCommentId") Long rootCommentId,
                                   @Param("userId") String userId,
                                   @Param("offset") int offset,
                                   @Param("pageSize") int pageSize);

    /** 某楼的回复总数（分页用）。 */
    @Select("SELECT COUNT(*) FROM easylive.video_comment_reply WHERE root_comment_id = #{rootCommentId} AND status = 0")
    long countByRoot(@Param("rootCommentId") Long rootCommentId);

    /**
     * 查某条回复所属的楼主评论 id。返回 null 表示该回复不存在或已删除。
     * 发回复时校验"回复对象必须与自己在同一楼下"。
     */
    @Select("SELECT root_comment_id FROM easylive.video_comment_reply WHERE id = #{id} AND status = 0")
    Long selectRootCommentIdByReplyId(@Param("id") Long id);

    @Update("UPDATE easylive.video_comment_reply SET like_count = like_count + 1 WHERE id = #{id}")
    int increaseLikeCount(@Param("id") Long id);

    @Update("UPDATE easylive.video_comment_reply SET like_count = IF(like_count > 0, like_count - 1, 0) WHERE id = #{id}")
    int decreaseLikeCount(@Param("id") Long id);
}
