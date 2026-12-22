package com.gsx.business.Comment.entity;

/**
 * 发布一级评论入参。
 */
public class CommentDto {

    /** 视频id，对应 video_info.video_id */
    private Long videoId;

    /** 评论内容（≤500 字） */
    private String content;

    public Long getVideoId() {
        return videoId;
    }

    public void setVideoId(Long videoId) {
        this.videoId = videoId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
