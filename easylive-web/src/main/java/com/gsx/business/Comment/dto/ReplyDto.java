package com.gsx.business.Comment.dto;

/**
 * 发布楼中回复入参。
 */
public class ReplyDto {

    /** 楼主评论id，对应 video_comment.id */
    private Long rootCommentId;

    /** 回复给哪条回复的id，-1 表示直接回复楼主 */
    private Long replyToId;

    /** 回复内容（≤500 字） */
    private String content;

    public Long getRootCommentId() {
        return rootCommentId;
    }

    public void setRootCommentId(Long rootCommentId) {
        this.rootCommentId = rootCommentId;
    }

    public Long getReplyToId() {
        return replyToId;
    }

    public void setReplyToId(Long replyToId) {
        this.replyToId = replyToId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
