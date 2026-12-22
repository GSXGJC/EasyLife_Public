package com.gsx.business.Comment.vo;

import java.time.LocalDateTime;

/**
 * 一级评论列表项。
 * 评论人昵称/头像来自 JOIN user_info，回复数来自 video_comment_reply 计数。
 */
public class CommentVO {

    private Long id;
    private Long videoId;
    private String userId;
    private String content;
    private Integer likeCount;
    private LocalDateTime createTime;

    /** 评论人昵称（JOIN user_info.nick_name） */
    private String nickName;
    /** 评论人头像（JOIN user_info.avatar） */
    private String avatar;
    /** 当前用户是否已点赞这条评论（未登录恒 false） */
    private boolean liked;
    /** 这条评论下的回复数 */
    private Integer replyCount;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getVideoId() { return videoId; }
    public void setVideoId(Long videoId) { this.videoId = videoId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public Integer getLikeCount() { return likeCount; }
    public void setLikeCount(Integer likeCount) { this.likeCount = likeCount; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getNickName() { return nickName; }
    public void setNickName(String nickName) { this.nickName = nickName; }

    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }

    public boolean isLiked() { return liked; }
    public void setLiked(boolean liked) { this.liked = liked; }

    public Integer getReplyCount() { return replyCount; }
    public void setReplyCount(Integer replyCount) { this.replyCount = replyCount; }
}
