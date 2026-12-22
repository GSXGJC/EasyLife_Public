package com.gsx.business.Comment.vo;

import java.time.LocalDateTime;

/**
 * 楼中回复列表项。
 * 回复人昵称/头像来自 JOIN user_info；被回复对象昵称由 reply_to_id 解析
 * （-1 时回退到楼主昵称）。
 */
public class ReplyVO {

    private Long id;
    private Long rootCommentId;
    private Long replyToId;
    private String userId;
    private String content;
    private Integer likeCount;
    private LocalDateTime createTime;

    /** 回复人昵称（JOIN user_info.nick_name） */
    private String nickName;
    /** 回复人头像（JOIN user_info.avatar） */
    private String avatar;
    /** 被回复对象的昵称（reply_to_id=-1 时是楼主昵称） */
    private String replyToNickName;
    /** 当前用户是否已点赞这条回复（未登录恒 false） */
    private boolean liked;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getRootCommentId() { return rootCommentId; }
    public void setRootCommentId(Long rootCommentId) { this.rootCommentId = rootCommentId; }

    public Long getReplyToId() { return replyToId; }
    public void setReplyToId(Long replyToId) { this.replyToId = replyToId; }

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

    public String getReplyToNickName() { return replyToNickName; }
    public void setReplyToNickName(String replyToNickName) { this.replyToNickName = replyToNickName; }

    public boolean isLiked() { return liked; }
    public void setLiked(boolean liked) { this.liked = liked; }
}
