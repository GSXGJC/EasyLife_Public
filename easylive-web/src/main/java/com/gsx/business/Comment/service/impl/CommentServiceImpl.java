package com.gsx.business.Comment.service.impl;

import com.gsx.Utils.ResultUtil.ResultCode;
import com.gsx.handler.ExceptionHandler.ServiceException;
import com.gsx.handler.UserHolder;
import com.gsx.mapper.CommentLikeMapper;
import com.gsx.mapper.VideoCommentMapper;
import com.gsx.mapper.VideoCommentReplyMapper;
import com.gsx.mapper.VideoMapper;
import com.gsx.business.Comment.service.CommentService;
import com.gsx.business.Comment.vo.CommentVO;
import com.gsx.business.Comment.vo.ReplyVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 评论业务实现。
 * 写操作都是"校验 + 插表 + 改计数"多步跨表，加 @Transactional 保证一起回滚。
 */
@Service
public class CommentServiceImpl implements CommentService {

    /** comment_like.target_type：0=一级评论，1=楼中回复 */
    private static final int TYPE_COMMENT = 0;
    private static final int TYPE_REPLY = 1;

    /** 回复对象的哨兵：-1 表示直接回复楼主 */
    private static final long REPLY_TO_ROOT = -1L;

    /** 评论/回复字数上限，与 video_comment.content varchar(500) 一致 */
    private static final int MAX_CONTENT_LENGTH = 500;

    private final VideoCommentMapper videoCommentMapper;
    private final VideoCommentReplyMapper videoCommentReplyMapper;
    private final CommentLikeMapper commentLikeMapper;
    private final VideoMapper videoMapper;

    CommentServiceImpl(@Autowired VideoCommentMapper videoCommentMapper,
                       @Autowired VideoCommentReplyMapper videoCommentReplyMapper,
                       @Autowired CommentLikeMapper commentLikeMapper,
                       @Autowired VideoMapper videoMapper) {
        this.videoCommentMapper = videoCommentMapper;
        this.videoCommentReplyMapper = videoCommentReplyMapper;
        this.commentLikeMapper = commentLikeMapper;
        this.videoMapper = videoMapper;
    }

    // ------------------------------------------------------------------
    // 读（公开，可选登录）
    // ------------------------------------------------------------------

    @Override
    public Map<String, Object> listComments(Long videoId, int page, int pageSize) {
        String userId = UserHolder.getUserId(); // 匿名时是 null，liked 子查询恒 0
        int offset = (page - 1) * pageSize;
        List<CommentVO> list = videoCommentMapper.selectListByVideo(videoId, userId, offset, pageSize);
        long total = videoCommentMapper.countByVideo(videoId);
        return buildPage(list, total, page, pageSize);
    }

    @Override
    public Map<String, Object> listReplies(Long rootCommentId, int page, int pageSize) {
        String userId = UserHolder.getUserId();
        int offset = (page - 1) * pageSize;
        List<ReplyVO> list = videoCommentReplyMapper.selectListByRoot(rootCommentId, userId, offset, pageSize);
        long total = videoCommentReplyMapper.countByRoot(rootCommentId);
        return buildPage(list, total, page, pageSize);
    }

    // ------------------------------------------------------------------
    // 写：发评论 / 发回复
    // ------------------------------------------------------------------

    @Override
    @Transactional
    public void addComment(Long videoId, String content) {
        String userId = requireLogin();
        String trimmed = validateContent(content);
        // 校验视频存在，防造出"孤儿评论"
        if (videoMapper.selectVideoById(videoId) == null) {
            throw new ServiceException("视频不存在");
        }
        videoCommentMapper.insert(videoId, userId, trimmed);
        videoMapper.increaseCommentCount(videoId);
    }

    @Override
    @Transactional
    public void addReply(Long rootCommentId, Long replyToId, String content) {
        String userId = requireLogin();
        String trimmed = validateContent(content);
        // 楼主评论必须存在，顺便拿到 video_id 去自增评论数
        Long videoId = videoCommentMapper.selectVideoIdById(rootCommentId);
        if (videoId == null) {
            throw new ServiceException("评论不存在");
        }
        long targetReplyId = replyToId == null ? REPLY_TO_ROOT : replyToId;
        // 回复对象必须与自己在同一楼下：被回复回复的 root_comment_id 必须等于本楼 id
        if (targetReplyId != REPLY_TO_ROOT) {
            Long targetRoot = videoCommentReplyMapper.selectRootCommentIdByReplyId(targetReplyId);
            if (targetRoot == null || !targetRoot.equals(rootCommentId)) {
                throw new ServiceException("回复对象不存在或不在同一楼下");
            }
        }
        videoCommentReplyMapper.insert(rootCommentId, targetReplyId, userId, trimmed);
        videoMapper.increaseCommentCount(videoId);
    }

    // ------------------------------------------------------------------
    // 写：点赞 / 取消点赞
    // ------------------------------------------------------------------

    @Override
    @Transactional
    public void likeComment(Long commentId) {
        String userId = requireLogin();
        if (commentLikeMapper.countByUserAndTarget(userId, TYPE_COMMENT, commentId) > 0) {
            throw new ServiceException("你已点过赞了");
        }
        commentLikeMapper.insert(userId, TYPE_COMMENT, commentId);
        videoCommentMapper.increaseLikeCount(commentId);
    }

    @Override
    @Transactional
    public void unlikeComment(Long commentId) {
        String userId = requireLogin();
        int deleted = commentLikeMapper.deleteByUserAndTarget(userId, TYPE_COMMENT, commentId);
        if (deleted == 0) {
            throw new ServiceException("你还未点赞，无法取消");
        }
        videoCommentMapper.decreaseLikeCount(commentId);
    }

    @Override
    @Transactional
    public void likeReply(Long replyId) {
        String userId = requireLogin();
        if (commentLikeMapper.countByUserAndTarget(userId, TYPE_REPLY, replyId) > 0) {
            throw new ServiceException("你已点过赞了");
        }
        commentLikeMapper.insert(userId, TYPE_REPLY, replyId);
        videoCommentReplyMapper.increaseLikeCount(replyId);
    }

    @Override
    @Transactional
    public void unlikeReply(Long replyId) {
        String userId = requireLogin();
        int deleted = commentLikeMapper.deleteByUserAndTarget(userId, TYPE_REPLY, replyId);
        if (deleted == 0) {
            throw new ServiceException("你还未点赞，无法取消");
        }
        videoCommentReplyMapper.decreaseLikeCount(replyId);
    }

    // ------------------------------------------------------------------
    // 私有工具
    // ------------------------------------------------------------------

    /** 取当前登录用户，没登录直接抛 401。 */
    private String requireLogin() {
        String userId = UserHolder.getUserId();
        if (userId == null) {
            throw new ServiceException(ResultCode.UNAUTHORIZED);
        }
        return userId;
    }

    /** 校验评论/回复内容：非空、去掉首尾空格、不超长。 */
    private String validateContent(String content) {
        if (content == null || content.trim().isEmpty()) {
            throw new ServiceException("评论内容不能为空");
        }
        String trimmed = content.trim();
        if (trimmed.length() > MAX_CONTENT_LENGTH) {
            throw new ServiceException("评论内容不能超过" + MAX_CONTENT_LENGTH + "字");
        }
        return trimmed;
    }

    /** 组装分页结果，与视频列表分页结构一致。 */
    private Map<String, Object> buildPage(List<?> list, long total, int page, int pageSize) {
        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("hasMore", (long) page * pageSize < total);
        return result;
    }
}
