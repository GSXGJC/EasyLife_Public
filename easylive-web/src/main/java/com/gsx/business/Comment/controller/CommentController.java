package com.gsx.business.Comment.controller;

import com.gsx.Utils.ResultUtil.Result;
import com.gsx.business.Comment.entity.CommentDto;
import com.gsx.business.Comment.dto.ReplyDto;
import com.gsx.business.Comment.service.CommentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 评论接口：一级评论 + 楼中回复 + 点赞。
 *
 * 登录规则（由 MyInterceptor 决定）：
 * - GET /video/comment/... 读接口 → 公开，带 token 时能解析出"我赞没赞"
 * - POST /video/comment/... 写/点赞 → 必须登录（不在 GET /video 白名单里）
 */
@RestController
public class CommentController {

    private final CommentService commentService;

    CommentController(@Autowired CommentService commentService) {
        this.commentService = commentService;
    }

    /** 某视频的一级评论分页（公开，可选登录） */
    @GetMapping("/video/comment/list")
    public Result<Map<String, Object>> listComments(@RequestParam Long videoId,
                                                    @RequestParam(defaultValue = "1") Integer page,
                                                    @RequestParam(defaultValue = "15") Integer pageSize) {
        return Result.success(commentService.listComments(videoId, page, pageSize));
    }

    /** 某楼的回复分页（公开，可选登录） */
    @GetMapping("/video/comment/reply/list")
    public Result<Map<String, Object>> listReplies(@RequestParam Long rootCommentId,
                                                   @RequestParam(defaultValue = "1") Integer page,
                                                   @RequestParam(defaultValue = "15") Integer pageSize) {
        return Result.success(commentService.listReplies(rootCommentId, page, pageSize));
    }

    /** 发一级评论（需登录） */
    @PostMapping("/video/comment")
    public Result<Void> addComment(@RequestBody CommentDto dto) {
        commentService.addComment(dto.getVideoId(), dto.getContent());
        return Result.success();
    }

    /** 发楼中回复（需登录） */
    @PostMapping("/video/comment/reply")
    public Result<Void> addReply(@RequestBody ReplyDto dto) {
        commentService.addReply(dto.getRootCommentId(), dto.getReplyToId(), dto.getContent());
        return Result.success();
    }

    /** 点赞一级评论（需登录） */
    @PostMapping("/video/comment/like/{commentId}")
    public Result<Void> likeComment(@PathVariable Long commentId) {
        commentService.likeComment(commentId);
        return Result.success();
    }

    /** 取消点赞一级评论（需登录） */
    @PostMapping("/video/comment/unlike/{commentId}")
    public Result<Void> unlikeComment(@PathVariable Long commentId) {
        commentService.unlikeComment(commentId);
        return Result.success();
    }

    /** 点赞楼中回复（需登录） */
    @PostMapping("/video/comment/reply/like/{replyId}")
    public Result<Void> likeReply(@PathVariable Long replyId) {
        commentService.likeReply(replyId);
        return Result.success();
    }

    /** 取消点赞楼中回复（需登录） */
    @PostMapping("/video/comment/reply/unlike/{replyId}")
    public Result<Void> unlikeReply(@PathVariable Long replyId) {
        commentService.unlikeReply(replyId);
        return Result.success();
    }
}
