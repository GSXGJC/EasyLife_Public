package com.gsx.mapper;

import com.gsx.business.Video.entity.Video;
import com.gsx.business.Video.vo.VideoVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.springframework.stereotype.Repository;

import java.util.List;

@Mapper
@Repository
public interface VideoMapper {

    /** 回填自增主键，供发布成功后的压制消息使用。 */
    @Options(useGeneratedKeys = true, keyProperty = "videoId")
    @Insert("""
            INSERT INTO  video_info (
                user_id, title, description, category,
                cover, video_url, duration, status
            ) VALUES (
                #{userId}, #{title}, #{description}, #{category},
                #{cover}, #{videoUrl}, #{duration}, #{status}
            )
            """)
    void insertVideo(Video video);

    /** 消费者只处理仍在压制中的投稿，重复消息无需再次压制。 */
    @Select("SELECT * FROM video_info WHERE video_id = #{videoId} AND status = 1")
    Video selectCompressing(Long videoId);

    /** 压制期间可能已被隐藏。只有仍为 1 时才能发布，并一次性写入最终文件信息。 */
    @Update("""
            UPDATE video_info SET status = 0, video_url = #{videoUrl},
                cover = #{cover}, duration = #{duration}
            WHERE video_id = #{videoId} AND status = 1
            """)
    int finishCompression(Video video);

    @Update("UPDATE video_info SET status = 3 WHERE video_id = #{videoId} AND status = 1")
    int hideUnplayable(Long videoId);

    /**
     * 分页查视频列表，LEFT JOIN user_info 拿作者昵称/头像。
     * v.* 的列靠 map-underscore-to-camel-case 自动映射成 camelCase 字段。
     * LIMIT 前一个数是跳过的行数（offset），后一个数是取几条。
     */
    @Select("""
            SELECT v.*, u.nick_name AS up_name, u.avatar AS up_avatar
            FROM video_info v
            LEFT JOIN user_info u ON v.user_id = u.user_id
            WHERE v.status = 0
            ORDER BY v.create_time DESC
            LIMIT #{offset}, #{pageSize}
            """)
    List<VideoVO> selectVideoList(@Param("offset") int offset, @Param("pageSize") int pageSize);

    /**
     * 查单个视频详情（同样 JOIN 作者信息）。
     */
    @Select("""
            SELECT v.*, u.nick_name AS up_name, u.avatar AS up_avatar
            FROM video_info v
            LEFT JOIN user_info u ON v.user_id = u.user_id
            WHERE v.video_id = #{videoId} AND v.status = 0
            """)
    VideoVO selectVideoById(@Param("videoId") Long videoId);

    /**
     * 总数，用于前端判断"还有没有下一页"。
     */
    @Select("SELECT COUNT(*) FROM video_info WHERE status = 0")
    long countVideo();

    /**
     * 查某个 up 主（当前登录用户）发布的视频，即「我的投稿」。
     * 旧版的 1 表示已删除，只有使用新成品路径的 1 才表示正在压制。
     */
    @Select("""
            SELECT v.*, u.nick_name AS up_name, u.avatar AS up_avatar
            FROM video_info v
            LEFT JOIN user_info u ON v.user_id = u.user_id
            WHERE v.user_id = #{userId}
              AND (v.status IN (0, 3) OR (v.status = 1 AND v.video_url LIKE '/api/storage/videos/%'))
            ORDER BY v.create_time DESC
            """)
    List<VideoVO> selectMyVideoList(@Param("userId") String userId);


    @Update("UPDATE video_info SET play_count = play_count + 1 WHERE video_id = #{videoId}")
    void increasePlayCount(@Param("videoId") Long videoId);
    // ------------------------------------------------------------------
    // 互动计数联动（点赞/收藏/投币时由 UserInteractionService 调用）
    // 设计：video_info 行内冗余计数器（bilibili 模型），互动时 +1/-1。
    // 减的时候用 IF(count > 0, count - 1, 0)：防止"取消一个没赞过的赞"
    // 或并发场景下把计数减成负数。
    // ------------------------------------------------------------------

    @Update("UPDATE video_info SET like_count = like_count + 1 WHERE video_id = #{videoId}")
    int increaseLikeCount(@Param("videoId") Long videoId);

    @Update("UPDATE video_info SET like_count = IF(like_count > 0, like_count - 1, 0) WHERE video_id = #{videoId}")
    int decreaseLikeCount(@Param("videoId") Long videoId);

    @Update("UPDATE video_info SET collect_count = collect_count + 1 WHERE video_id = #{videoId}")
    int increaseCollectCount(@Param("videoId") Long videoId);

    @Update("UPDATE video_info SET collect_count = IF(collect_count > 0, collect_count - 1, 0) WHERE video_id = #{videoId}")
    int decreaseCollectCount(@Param("videoId") Long videoId);

    @Update("UPDATE video_info SET coin_count = coin_count + #{coinCount} WHERE video_id = #{videoId}")
    int increaseCoinCount(@Param("videoId") Long videoId, @Param("coinCount") Integer coinCount);

    /**
     * 评论数 +1。发一级评论、发楼中回复时都算一条评论（bilibili 模型）。
     */
    @Update("UPDATE video_info SET comment_count = comment_count + 1 WHERE video_id = #{videoId}")
    int increaseCommentCount(@Param("videoId") Long videoId);
}
