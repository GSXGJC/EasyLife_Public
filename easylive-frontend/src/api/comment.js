/**
 * 评论接口层（一级评论 + 楼中回复 + 点赞）
 *
 * 后端约定（easylive-web CommentController）：
 *   GET  /video/comment/list?videoId=&page=&pageSize=           一级评论分页（公开，可选登录）
 *   GET  /video/comment/reply/list?rootCommentId=&page=&pageSize=  某楼回复分页（公开，可选登录）
 *   POST /video/comment           发一级评论（需登录）body {videoId, content}
 *   POST /video/comment/reply     发回复（需登录）body {rootCommentId, replyToId, content}
 *   POST /video/comment/like/{commentId}        点赞一级评论
 *   POST /video/comment/unlike/{commentId}      取消点赞一级评论
 *   POST /video/comment/reply/like/{replyId}    点赞回复
 *   POST /video/comment/reply/unlike/{replyId}  取消点赞回复
 *
 * 列表返回 {list, total, hasMore}，list 项含 nickName/avatar/likeCount/liked。
 */
import { request } from '@/api/http.js'

/** 分页查一级评论 */
export function getCommentList(videoId, page = 1, pageSize = 15) {
  return request(`/video/comment/list?videoId=${videoId}&page=${page}&pageSize=${pageSize}`).then(
    (r) => r.data
  )
}

/** 分页查某楼的回复 */
export function getReplyList(rootCommentId, page = 1, pageSize = 10) {
  return request(
    `/video/comment/reply/list?rootCommentId=${rootCommentId}&page=${page}&pageSize=${pageSize}`
  ).then((r) => r.data)
}

/** 发一级评论 */
export function addComment(videoId, content) {
  return request('/video/comment', { method: 'POST', body: { videoId, content } })
}

/** 发楼中回复（replyToId 为 -1 表示直接回复楼主） */
export function addReply(rootCommentId, replyToId, content) {
  return request('/video/comment/reply', {
    method: 'POST',
    body: { rootCommentId, replyToId, content }
  })
}

/** 点赞一级评论 */
export function likeComment(commentId) {
  return request(`/video/comment/like/${commentId}`, { method: 'POST' })
}

/** 取消点赞一级评论 */
export function unlikeComment(commentId) {
  return request(`/video/comment/unlike/${commentId}`, { method: 'POST' })
}

/** 点赞回复 */
export function likeReply(replyId) {
  return request(`/video/comment/reply/like/${replyId}`, { method: 'POST' })
}

/** 取消点赞回复 */
export function unlikeReply(replyId) {
  return request(`/video/comment/reply/unlike/${replyId}`, { method: 'POST' })
}
