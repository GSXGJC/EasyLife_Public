<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import BaseIcon from '@/components/common/BaseIcon.vue'
import {
  getCommentList,
  getReplyList,
  addComment,
  addReply,
  likeComment,
  unlikeComment,
  likeReply,
  unlikeReply
} from '@/api/comment.js'
import { useAuth } from '@/composables/useAuth.js'
import { formatCount, formatDate } from '@/utils/format.js'

const props = defineProps({
  videoId: { type: [Number, String], required: true }
})

const { isLoggedIn, showLogin } = useAuth()

const MAX_CONTENT = 500
const PAGE_SIZE = 15
const REPLY_PAGE_SIZE = 10

const comments = ref([])
const total = ref(0)
const page = ref(1)
const hasMore = ref(true)
const loading = ref(false)
const loadingMore = ref(false)
const sentinel = ref(null)

const commentText = ref('')
const submitting = ref(false)
const notice = ref('')

let observer = null
let noticeTimer = null

onMounted(() => {
  loadFirstPage()
  setupObserver()
})

onBeforeUnmount(() => {
  observer?.disconnect()
  clearTimeout(noticeTimer)
})

/** 给每条评论补齐客户端状态字段（回复列表/展开态/内联回复框） */
function normalizeComment(c) {
  return {
    ...c,
    replies: [],
    expanded: false,
    replyPage: 0,
    replyHasMore: false,
    replyLoading: false,
    replyActive: false,
    replyTarget: null, // null=回复楼主，否则是 {id, nickName}
    replyText: '',
    replySubmitting: false
  }
}

async function loadFirstPage() {
  loading.value = true
  try {
    const result = await getCommentList(props.videoId, 1, PAGE_SIZE)
    comments.value = result.list.map(normalizeComment)
    total.value = result.total
    page.value = 1
    hasMore.value = result.hasMore
  } catch (e) {
    if (!isAuthError(e)) showNotice(e?.message || '评论加载失败')
    comments.value = []
    hasMore.value = false
  } finally {
    loading.value = false
  }
}

async function loadMore() {
  if (loading.value || loadingMore.value || !hasMore.value) return
  loadingMore.value = true
  try {
    const result = await getCommentList(props.videoId, page.value + 1, PAGE_SIZE)
    comments.value.push(...result.list.map(normalizeComment))
    page.value += 1
    hasMore.value = result.hasMore
  } catch (e) {
    if (!isAuthError(e)) showNotice(e?.message || '加载失败')
  } finally {
    loadingMore.value = false
  }
}

function setupObserver() {
  observer = new IntersectionObserver(
    (entries) => {
      if (entries[0]?.isIntersecting) loadMore()
    },
    { rootMargin: '120px 0px' }
  )
  if (sentinel.value) observer.observe(sentinel.value)
}

/** 发表一级评论（需登录），成功后重拉第一页让新评论置顶 */
async function submitComment() {
  if (!isLoggedIn.value) {
    showLogin()
    return
  }
  const content = commentText.value.trim()
  if (!content) return
  submitting.value = true
  try {
    await addComment(Number(props.videoId), content)
    commentText.value = ''
    showNotice('评论成功')
    await loadFirstPage()
  } catch (e) {
    if (!isAuthError(e)) showNotice(e?.message || '评论失败，请重试')
  } finally {
    submitting.value = false
  }
}

/** 点赞 / 取消点赞一级评论（乐观更新） */
async function toggleCommentLike(c) {
  if (!isLoggedIn.value) {
    showLogin()
    return
  }
  try {
    if (c.liked) {
      await unlikeComment(c.id)
      c.liked = false
      c.likeCount = Math.max(0, (c.likeCount || 0) - 1)
    } else {
      await likeComment(c.id)
      c.liked = true
      c.likeCount = (c.likeCount || 0) + 1
    }
  } catch (e) {
    if (!isAuthError(e)) showNotice(e?.message || '操作失败，请重试')
  }
}

/** 展开/收起某楼的回复 */
function toggleReplies(c) {
  c.expanded = !c.expanded
  if (c.expanded && c.replies.length === 0) loadReplies(c)
}

/** 加载某楼回复（分页） */
async function loadReplies(c) {
  if (c.replyLoading) return
  c.replyLoading = true
  try {
    const result = await getReplyList(c.id, c.replyPage + 1, REPLY_PAGE_SIZE)
    c.replies.push(...result.list)
    c.replyPage += 1
    c.replyHasMore = result.hasMore
  } catch (e) {
    if (!isAuthError(e)) showNotice(e?.message || '回复加载失败')
  } finally {
    c.replyLoading = false
  }
}

/** 打开内联回复框（target=null 表示回复楼主，否则回复某条回复） */
function openReply(c, target) {
  if (!isLoggedIn.value) {
    showLogin()
    return
  }
  c.replyActive = true
  c.replyTarget = target
}

function replyPlaceholder(c) {
  return c.replyTarget ? `回复 @${c.replyTarget.nickName}` : '回复楼主'
}

/** 发送回复，成功后重拉该楼第一页回复 */
async function submitReply(c) {
  const content = c.replyText.trim()
  if (!content || c.replySubmitting) return
  c.replySubmitting = true
  try {
    const targetId = c.replyTarget ? c.replyTarget.id : -1
    await addReply(c.id, targetId, content)
    c.replyText = ''
    c.replyActive = false
    c.replyTarget = null
    c.replyCount = (c.replyCount || 0) + 1
    // 重置回复列表，按时间正序重拉第一页
    c.replies = []
    c.replyPage = 0
    c.replyHasMore = false
    c.expanded = true
    await loadReplies(c)
    showNotice('回复成功')
  } catch (e) {
    if (!isAuthError(e)) showNotice(e?.message || '回复失败，请重试')
  } finally {
    c.replySubmitting = false
  }
}

/** 点赞 / 取消点赞回复（乐观更新） */
async function toggleReplyLike(r) {
  if (!isLoggedIn.value) {
    showLogin()
    return
  }
  try {
    if (r.liked) {
      await unlikeReply(r.id)
      r.liked = false
      r.likeCount = Math.max(0, (r.likeCount || 0) - 1)
    } else {
      await likeReply(r.id)
      r.liked = true
      r.likeCount = (r.likeCount || 0) + 1
    }
  } catch (e) {
    if (!isAuthError(e)) showNotice(e?.message || '操作失败，请重试')
  }
}

function isAuthError(e) {
  return [401, 1004, 1005].includes(e?.code)
}

function showNotice(msg) {
  notice.value = msg
  clearTimeout(noticeTimer)
  noticeTimer = setTimeout(() => (notice.value = ''), 3000)
}

function avatarInitial(name) {
  return (name || 'U').charAt(0).toUpperCase()
}
</script>

<template>
  <section class="comment-section">
    <h2 class="comment-section__title">评论 {{ total ? `(${formatCount(total)})` : '' }}</h2>

    <!-- 发表评论 -->
    <div class="comment-section__composer">
      <textarea
        v-model="commentText"
        class="comment-section__input"
        rows="3"
        :maxlength="MAX_CONTENT"
        placeholder="发一条友善的评论吧"
      ></textarea>
      <div class="comment-section__composer-footer">
        <span class="comment-section__count">{{ commentText.length }}/{{ MAX_CONTENT }}</span>
        <button
          type="button"
          class="comment-section__submit"
          :disabled="submitting || !commentText.trim()"
          @click="submitComment"
        >
          发表评论
        </button>
      </div>
    </div>

    <!-- 评论列表 -->
    <div v-if="loading" class="comment-section__empty">评论加载中...</div>
    <ul v-else class="comment-section__list">
      <li v-for="c in comments" :key="c.id" class="comment-section__item">
        <img
          v-if="c.avatar"
          class="comment-section__avatar"
          :src="c.avatar"
          :alt="c.nickName"
        />
        <div v-else class="comment-section__avatar comment-section__avatar--text">
          {{ avatarInitial(c.nickName) }}
        </div>

        <div class="comment-section__body">
          <div class="comment-section__head">
            <span class="comment-section__name">{{ c.nickName }}</span>
            <span class="comment-section__time">{{ formatDate(c.createTime) }}</span>
          </div>
          <p class="comment-section__content">{{ c.content }}</p>

          <div class="comment-section__actions">
            <button
              type="button"
              class="comment-section__like"
              :class="{ 'is-like': c.liked }"
              @click="toggleCommentLike(c)"
            >
              <BaseIcon name="like" :size="14" />
              <span>{{ c.likeCount || 0 }}</span>
            </button>
            <button type="button" class="comment-section__reply-btn" @click="openReply(c, null)">
              回复
            </button>
          </div>

          <!-- 展开/收起回复 -->
          <button
            v-if="c.replyCount > 0"
            type="button"
            class="comment-section__toggle"
            @click="toggleReplies(c)"
          >
            {{ c.expanded ? '收起回复' : `展开 ${c.replyCount} 条回复` }}
          </button>

          <!-- 回复列表 -->
          <div v-if="c.expanded" class="comment-section__replies">
            <ul class="comment-section__reply-list">
              <li v-for="r in c.replies" :key="r.id" class="comment-section__reply">
                <p class="comment-section__reply-line">
                  <span class="comment-section__reply-name">{{ r.nickName }}</span>
                  <span v-if="r.replyToId !== -1" class="comment-section__reply-to">
                    回复 @{{ r.replyToNickName }}
                  </span>
                  <span class="comment-section__reply-colon">：</span>
                  <span class="comment-section__reply-content">{{ r.content }}</span>
                </p>
                <div class="comment-section__reply-meta">
                  <button
                    type="button"
                    class="comment-section__like"
                    :class="{ 'is-like': r.liked }"
                    @click="toggleReplyLike(r)"
                  >
                    <BaseIcon name="like" :size="12" />
                    <span>{{ r.likeCount || 0 }}</span>
                  </button>
                  <button
                    type="button"
                    class="comment-section__reply-btn"
                    @click="openReply(c, r)"
                  >
                    回复
                  </button>
                  <span class="comment-section__reply-time">{{ formatDate(r.createTime) }}</span>
                </div>
              </li>
            </ul>

            <button
              v-if="c.replyHasMore"
              type="button"
              class="comment-section__more-replies"
              :disabled="c.replyLoading"
              @click="loadReplies(c)"
            >
              {{ c.replyLoading ? '加载中...' : '加载更多回复' }}
            </button>
          </div>

          <!-- 内联回复框 -->
          <div v-if="c.replyActive" class="comment-section__reply-composer">
            <textarea
              v-model="c.replyText"
              rows="2"
              :maxlength="MAX_CONTENT"
              :placeholder="replyPlaceholder(c)"
            ></textarea>
            <div class="comment-section__reply-composer-footer">
              <button
                type="button"
                class="comment-section__submit"
                :disabled="c.replySubmitting || !c.replyText.trim()"
                @click="submitReply(c)"
              >
                发送
              </button>
            </div>
          </div>
        </div>
      </li>
    </ul>

    <!-- 底部哨兵：触发加载更多 -->
    <div ref="sentinel" class="comment-section__more">
      <template v-if="loadingMore">
        <span class="comment-section__spinner"></span>
        <span>加载中...</span>
      </template>
      <template v-else-if="!hasMore && comments.length > 0">
        <span>— 没有更多评论啦 —</span>
      </template>
    </div>

    <p v-if="notice" class="comment-section__notice">{{ notice }}</p>
  </section>
</template>

<style scoped>
.comment-section {
  margin-top: var(--space-6);
  padding-top: var(--space-4);
  border-top: 1px solid var(--color-border-strong);
}

.comment-section__title {
  margin-bottom: var(--space-4);
  font-size: var(--font-size-title);
  font-weight: 600;
  color: var(--color-text);
}

/* 发表评论 */
.comment-section__composer {
  padding: var(--space-4);
  border-radius: var(--radius-md);
  background-color: var(--color-bg-elevated);
  box-shadow: var(--shadow-card);
}

.comment-section__input,
.comment-section__reply-composer textarea {
  width: 100%;
  padding: var(--space-2) var(--space-3);
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-sm);
  background-color: var(--color-bg);
  color: var(--color-text);
  font-size: var(--font-size-base);
  line-height: 1.6;
  resize: vertical;
}

.comment-section__input:focus,
.comment-section__reply-composer textarea:focus {
  border-color: var(--color-primary);
  outline: none;
}

.comment-section__composer-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: var(--space-2);
}

.comment-section__count {
  font-size: var(--font-size-sm);
  color: var(--color-text-muted);
}

.comment-section__submit {
  padding: var(--space-1) var(--space-4);
  border-radius: 999px;
  background-color: var(--color-primary);
  color: #ffffff;
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: background-color var(--transition-fast);
}

.comment-section__submit:hover:not(:disabled) {
  background-color: var(--color-primary-hover);
}

.comment-section__submit:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

/* 列表 */
.comment-section__list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.comment-section__empty {
  padding: var(--space-6) 0;
  text-align: center;
  color: var(--color-text-muted);
  font-size: var(--font-size-sm);
}

.comment-section__item {
  display: flex;
  gap: var(--space-3);
  padding: var(--space-4) 0;
  border-bottom: 1px solid var(--color-border);
}

.comment-section__avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  object-fit: cover;
  flex-shrink: 0;
  background-color: var(--color-bg-elevated);
}

.comment-section__avatar--text {
  background: linear-gradient(135deg, var(--color-primary), var(--color-primary-hover));
  color: #ffffff;
  font-size: 15px;
  font-weight: 600;
}

.comment-section__body {
  flex: 1;
  min-width: 0;
}

.comment-section__head {
  display: flex;
  align-items: baseline;
  gap: var(--space-2);
}

.comment-section__name {
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text);
}

.comment-section__time {
  font-size: var(--font-size-sm);
  color: var(--color-text-muted);
}

.comment-section__content {
  margin-top: var(--space-1);
  font-size: var(--font-size-base);
  line-height: 1.6;
  color: var(--color-text);
  white-space: pre-wrap;
  word-break: break-word;
}

.comment-section__actions {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  margin-top: var(--space-2);
}

.comment-section__like {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  padding: 0;
  color: var(--color-text-muted);
  font-size: var(--font-size-sm);
  transition: color var(--transition-fast);
}

.comment-section__like:hover {
  color: var(--color-text);
}

.comment-section__like.is-like {
  color: var(--color-danger);
}

.comment-section__reply-btn {
  padding: 0;
  color: var(--color-text-muted);
  font-size: var(--font-size-sm);
  transition: color var(--transition-fast);
}

.comment-section__reply-btn:hover {
  color: var(--color-primary);
}

.comment-section__toggle {
  margin-top: var(--space-2);
  padding: 0;
  color: var(--color-text-muted);
  font-size: var(--font-size-sm);
}

.comment-section__toggle:hover {
  color: var(--color-primary);
}

/* 回复区 */
.comment-section__replies {
  margin-top: var(--space-3);
  padding: var(--space-3);
  border-radius: var(--radius-sm);
  background-color: var(--color-bg-elevated);
}

.comment-section__reply-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.comment-section__reply {
  padding: var(--space-2) 0;
}

.comment-section__reply + .comment-section__reply {
  border-top: 1px solid var(--color-border);
}

.comment-section__reply-line {
  font-size: var(--font-size-sm);
  line-height: 1.6;
  color: var(--color-text);
  word-break: break-word;
}

.comment-section__reply-name {
  font-weight: 600;
  color: var(--color-text);
}

.comment-section__reply-to {
  color: var(--color-text-muted);
}

.comment-section__reply-colon {
  color: var(--color-text-secondary);
}

.comment-section__reply-content {
  color: var(--color-text);
}

.comment-section__reply-meta {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  margin-top: var(--space-1);
}

.comment-section__reply-time {
  margin-left: auto;
  font-size: var(--font-size-sm);
  color: var(--color-text-muted);
}

.comment-section__more-replies {
  margin-top: var(--space-2);
  padding: 0;
  color: var(--color-text-muted);
  font-size: var(--font-size-sm);
}

.comment-section__more-replies:hover:not(:disabled) {
  color: var(--color-primary);
}

/* 内联回复框 */
.comment-section__reply-composer {
  margin-top: var(--space-3);
}

.comment-section__reply-composer textarea {
  font-size: var(--font-size-sm);
}

.comment-section__reply-composer-footer {
  display: flex;
  justify-content: flex-end;
  margin-top: var(--space-2);
}

/* 底部加载 */
.comment-section__more {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  min-height: 48px;
  color: var(--color-text-muted);
  font-size: var(--font-size-sm);
}

.comment-section__spinner {
  width: 16px;
  height: 16px;
  border: 2px solid var(--color-border-strong);
  border-top-color: var(--color-primary);
  border-radius: 50%;
  animation: comment-section-spin 0.8s linear infinite;
}

@keyframes comment-section-spin {
  to {
    transform: rotate(360deg);
  }
}

.comment-section__notice {
  margin-top: var(--space-2);
  font-size: var(--font-size-sm);
  color: var(--color-danger);
}
</style>
