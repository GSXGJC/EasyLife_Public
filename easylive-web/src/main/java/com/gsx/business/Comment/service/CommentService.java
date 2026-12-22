package com.gsx.business.Comment.service;

import java.util.Map;

/**
 * 评论业务：一级评论 + 楼中回复 + 点赞。
 * 读接口公开（可选登录），写接口从 UserHolder 取当前登录用户（不传 userId）。
 */
public interface CommentService {

    /**
     * 分页查某视频的一级评论，返回 {list, total, hasMore}。
     */
    Map<String, Object> listComments(Long videoId, int page, int pageSize);

    /**
     * 分页查某楼的回复，返回 {list, total, hasMore}。
     */
    Map<String, Object> listReplies(Long rootCommentId, int page, int pageSize);

    /**
     * 发一级评论（需登录）。视频不存在/内容为空或超长抛业务异常。
     */
    void addComment(Long videoId, String content);

    /**
     * 发楼中回复（需登录）。replyToId 为 -1 表示直接回复楼主，否则必须与自身同一楼。
     */
    void addReply(Long rootCommentId, Long replyToId, String content);

    /** 点赞一级评论（需登录）。 */
    void likeComment(Long commentId);

    /** 取消点赞一级评论（需登录）。 */
    void unlikeComment(Long commentId);

    /** 点赞楼中回复（需登录）。 */
    void likeReply(Long replyId);

    /** 取消点赞楼中回复（需登录）。 */
    void unlikeReply(Long replyId);
}
