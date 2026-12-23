<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Search, Promotion, ChatDotRound, Bell, User, Tickets,
  Check, Refresh
} from '@element-plus/icons-vue'
import PageHeader from '../../components/common/PageHeader.vue'
import EmptyState from '../../components/common/EmptyState.vue'
import { quickReplies } from '../../mock/messages'
import {
  fetchConversations,
  markAllRead as markAllReadApi,
  markConversationRead,
  sendMessage as sendMessageApi,
  type Conversation,
  type ConversationType
} from '../../api/message'

type LocalConversation = Conversation

const router = useRouter()

const list = ref<LocalConversation[]>([])
const activeId = ref('')
const keyword = ref('')
const category = ref<'all' | ConversationType>('all')
const draft = ref('')
const chatBody = ref<HTMLElement | null>(null)

const categoryTabs = [
  { key: 'all' as const, label: '全部消息' },
  { key: 'task' as const, label: '任务通知' },
  { key: 'system' as const, label: '系统通知' }
]

const filteredList = computed(() => {
  const key = keyword.value.trim()
  return list.value.filter((item) => {
    const matchCategory = category.value === 'all' || item.type === category.value
    const matchKeyword = !key
      || item.name.includes(key)
      || item.taskTitle.includes(key)
      || item.messages.some((message) => message.text.includes(key))
    return matchCategory && matchKeyword
  })
})

const activeConversation = computed(() => list.value.find((item) => item.id === activeId.value) ?? null)
const totalUnread = computed(() => list.value.reduce((sum, item) => sum + item.unread, 0))
const taskUnread = computed(() => list.value.filter((item) => item.type === 'task').reduce((sum, item) => sum + item.unread, 0))
const systemUnread = computed(() => list.value.filter((item) => item.type === 'system').reduce((sum, item) => sum + item.unread, 0))

function countOf(key: 'all' | ConversationType) {
  if (key === 'all') return list.value.length
  return list.value.filter((item) => item.type === key).length
}

async function selectConversation(id: string) {
  activeId.value = id
  const target = list.value.find((item) => item.id === id)
  if (target && target.unread > 0) {
    target.unread = 0
    try {
      await markConversationRead(id)
    } catch {
      // 标记已读失败不影响阅读
    }
  }
  nextTick(scrollToBottom)
}

function scrollToBottom() {
  if (chatBody.value) chatBody.value.scrollTop = chatBody.value.scrollHeight
}

async function sendMessage(text?: string) {
  const content = (text ?? draft.value).trim()
  if (!content) return
  if (!activeConversation.value) {
    ElMessage.warning('请先选择一位联系人')
    return
  }
  if (activeConversation.value.type === 'system') {
    ElMessage.info('系统通知不支持回复')
    return
  }
  try {
    const message = await sendMessageApi(activeConversation.value.id, content)
    activeConversation.value.messages.push(message)
    activeConversation.value.updatedAt = message.time
    draft.value = ''
    await nextTick()
    scrollToBottom()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '发送失败，请稍后重试')
  }
}

async function markAllRead() {
  try {
    await markAllReadApi()
    list.value.forEach((item) => {
      item.unread = 0
    })
    ElMessage.success('已将全部消息标记为已读')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败，请稍后重试')
  }
}

onMounted(async () => {
  try {
    list.value = await fetchConversations()
    activeId.value = list.value[0]?.id ?? ''
    await nextTick()
    scrollToBottom()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '消息加载失败')
  }
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      title="消息中心"
      description="与互助伙伴沟通任务细节，接收任务进度和平台通知。"
      :breadcrumb="[{ label: '首页', to: '/home' }, { label: '消息中心' }]"
    >
      <template #actions>
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" @click="markAllRead">
          <el-icon><Check /></el-icon> 全部已读
        </el-button>
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" @click="router.back()">
          <el-icon><Refresh /></el-icon> 返回上一页
        </el-button>
      </template>
    </PageHeader>

    <section class="chat-layout">
      <aside class="conversation-panel">
        <div class="panel-head">
          <div class="panel-title">
            <h2>会话列表</h2>
            <span>{{ totalUnread }} 条未读</span>
          </div>
          <el-input v-model="keyword" class="ticket-input" clearable placeholder="搜索联系人或任务" :prefix-icon="Search" />
        </div>

        <div class="category-row">
          <button
            v-for="tab in categoryTabs"
            :key="tab.key"
            type="button"
            class="category-tab"
            :class="{ active: category === tab.key }"
            @click="category = tab.key"
          >
            {{ tab.label }}
            <small>{{ countOf(tab.key) }}</small>
          </button>
        </div>

        <div class="conversation-list">
          <button
            v-for="item in filteredList"
            :key="item.id"
            type="button"
            class="conversation-item"
            :class="{ active: item.id === activeId, unread: item.unread > 0 }"
            @click="selectConversation(item.id)"
          >
            <el-avatar :size="38" class="avatar-soft">{{ item.avatar }}</el-avatar>
            <div class="conversation-info">
              <div class="conversation-top">
                <strong>{{ item.name }}</strong>
                <time>{{ item.updatedAt }}</time>
              </div>
              <p>
                <el-icon><component :is="item.type === 'system' ? Bell : Tickets" /></el-icon>
                {{ item.taskTitle }}
              </p>
              <span class="preview">{{ item.messages[item.messages.length - 1]?.text }}</span>
            </div>
            <span v-if="item.unread" class="unread-dot">{{ item.unread }}</span>
          </button>

          <EmptyState
            v-if="!filteredList.length"
            size="sm"
            title="没有匹配的会话"
            description="换个关键词，或切换到其他消息分类看看。"
            :icon="ChatDotRound"
          />
        </div>

        <div class="panel-foot">
          <span>任务通知 {{ taskUnread }} 条未读</span>
          <span>系统通知 {{ systemUnread }} 条未读</span>
        </div>
      </aside>

      <section v-if="activeConversation" class="chat-panel">
        <header class="chat-header">
          <div class="chat-user">
            <el-avatar :size="40" class="avatar-soft">{{ activeConversation.avatar }}</el-avatar>
            <div>
              <strong>{{ activeConversation.name }}</strong>
              <span>
                <el-icon><component :is="activeConversation.type === 'system' ? Bell : ChatDotRound" /></el-icon>
                {{ activeConversation.taskTitle }}
              </span>
            </div>
          </div>
          <div class="chat-actions">
            <el-tag size="small" effect="plain">{{ activeConversation.type === 'system' ? '系统通知' : '任务沟通' }}</el-tag>
            <el-button size="small" text @click="ElMessage.info('演示环境暂不支持查看对方主页')">
              <el-icon><User /></el-icon> 主页
            </el-button>
          </div>
        </header>

        <div ref="chatBody" class="chat-body">
          <div
            v-for="message in activeConversation.messages"
            :key="message.id"
            class="message-row"
            :class="message.from === 'me' ? 'mine' : 'theirs'"
          >
            <el-avatar :size="30" class="message-avatar" :class="{ mine: message.from === 'me' }">
              {{ message.from === 'me' ? '我' : activeConversation.avatar }}
            </el-avatar>
            <div class="bubble-wrap">
              <div class="bubble">{{ message.text }}</div>
              <time>{{ message.time }}</time>
            </div>
          </div>
        </div>

        <footer class="chat-footer">
          <template v-if="activeConversation.type === 'task'">
            <div class="quick-replies">
              <button v-for="reply in quickReplies" :key="reply" type="button" @click="sendMessage(reply)">{{ reply }}</button>
            </div>
            <div class="input-row">
              <el-input
                v-model="draft"
                type="textarea"
                :rows="2"
                resize="none"
                maxlength="200"
                placeholder="输入消息，Enter 发送，Shift + Enter 换行"
                @keydown.enter.exact.prevent="sendMessage()"
              />
              <el-button type="primary" class="send-button btn-sticker" @click="sendMessage()">
                <el-icon><Promotion /></el-icon> 发送
              </el-button>
            </div>
          </template>
          <div v-else class="system-tip">
            <el-icon><Bell /></el-icon>
            这是平台系统通知，不支持直接回复。如需帮助请联系平台运营团队。
          </div>
        </footer>
      </section>

      <section v-else class="chat-panel empty-panel">
        <EmptyState title="选择左侧会话开始查看消息" description="任务沟通与系统通知都会集中显示在这里。" :icon="ChatDotRound" />
      </section>
    </section>
  </div>
</template>

<style scoped lang="scss">
.chat-layout {
  display: grid;
  grid-template-columns: 320px minmax(0, 1fr);
  min-height: 620px;
  border: 1.5px solid #e3d2b4;
  border-radius: 16px;
  background: linear-gradient(170deg, #fffdf7, #fbf3e2);
  box-shadow: var(--shadow-paper);
  overflow: hidden;
}
.conversation-panel { display: flex; flex-direction: column; border-right: 1px solid var(--color-border-soft); min-height: 0; }
.panel-head { padding: 16px; border-bottom: 1px solid var(--color-border-soft); }
.panel-title { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 10px; }
.panel-title h2 { margin: 0; color: var(--color-text-primary); font-family: var(--font-slogan); font-size: var(--text-lg); font-weight: 900; }
.panel-title span { color: var(--color-primary); font-size: 10px; }
.category-row { display: flex; gap: 6px; padding: 10px 12px; border-bottom: 1px solid var(--color-border-soft); }
.category-tab {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 10px;
  border: 1px solid transparent;
  border-radius: var(--radius-pill);
  color: var(--color-text-secondary);
  background: var(--color-bg-subtle);
  font-size: 11px;
  cursor: pointer;
  transition: all var(--transition-fast);
}
.category-tab small { color: var(--color-text-muted); font-family: var(--font-number); font-size: 9px; }
.category-tab:hover { color: var(--color-primary); }
.category-tab.active { color: var(--color-primary-dark); border-color: var(--color-primary); background: var(--color-primary-soft); font-weight: 800; box-shadow: 1.5px 1.5px 0 rgba(42, 27, 18, 0.12); transform: rotate(-1deg); }
.category-tab.active small { color: var(--color-primary-dark); }

.conversation-list { flex: 1; overflow-y: auto; padding: 6px; min-height: 0; }
.conversation-item {
  position: relative;
  display: flex;
  gap: 10px;
  width: 100%;
  padding: 11px;
  border: 0;
  border-radius: var(--radius-md);
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background var(--transition-fast);
}
.conversation-item:hover { background: var(--color-bg-subtle); }
.conversation-item.active { background: var(--color-primary-soft); }
.conversation-info { min-width: 0; flex: 1; }
.conversation-top { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.conversation-top strong { color: var(--color-text-primary); font-size: var(--text-sm); }
.conversation-top time { color: var(--color-text-placeholder); font-size: 9px; }
.conversation-info p {
  display: flex;
  align-items: center;
  gap: 4px;
  margin: 5px 0 3px;
  color: var(--color-text-muted);
  font-size: 10px;
}
.preview {
  display: block;
  overflow: hidden;
  color: var(--color-text-placeholder);
  font-size: 10px;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.conversation-item.unread .conversation-top strong { font-weight: var(--weight-bold); }
.conversation-item.unread .preview { color: var(--color-text-secondary); }
.unread-dot {
  position: absolute;
  top: 12px;
  right: 10px;
  min-width: 16px;
  height: 16px;
  display: grid;
  place-items: center;
  padding: 0 4px;
  border-radius: var(--radius-pill);
  color: #fff;
  background: var(--color-danger);
  font-family: var(--font-number);
  font-size: 9px;
}
.panel-foot {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 14px;
  border-top: 1px solid var(--color-border-soft);
  color: var(--color-text-placeholder);
  font-size: 9px;
}

.chat-panel { display: flex; flex-direction: column; min-width: 0; min-height: 0; }
.chat-header { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 14px 20px; border-bottom: 1px solid var(--color-border-soft); }
.chat-user { display: flex; align-items: center; gap: 11px; }
.chat-user strong { display: block; color: var(--color-text-primary); font-size: var(--text-base); }
.chat-user span { display: flex; align-items: center; gap: 4px; margin-top: 3px; color: var(--color-text-muted); font-size: 10px; }
.chat-actions { display: flex; align-items: center; gap: 8px; }

.chat-body { flex: 1; overflow-y: auto; display: flex; flex-direction: column; gap: 15px; padding: 20px; background: var(--color-bg-subtle); min-height: 300px; }
.message-row { display: flex; gap: 8px; max-width: 74%; }
.message-row.theirs { align-self: flex-start; }
.message-row.mine { align-self: flex-end; flex-direction: row-reverse; }
.message-avatar { flex-shrink: 0; color: var(--color-primary-dark); background: var(--color-primary-soft-2); font-size: 11px; }
.message-avatar.mine { color: #fff; background: var(--color-primary); }
.bubble-wrap { display: grid; gap: 4px; }
.message-row.mine .bubble-wrap { justify-items: end; }
.bubble {
  padding: 10px 13px;
  border-radius: var(--radius-md);
  color: var(--color-text-secondary);
  background: #fffdf7;
  border: 1px solid #efe4cd;
  font-size: var(--text-sm);
  line-height: 1.75;
  box-shadow: var(--shadow-xs);
}
.message-row.mine .bubble { color: #fff; background: var(--color-primary); }
.bubble-wrap time { color: var(--color-text-placeholder); font-size: 9px; }

.chat-footer { padding: 12px 18px 16px; border-top: 1px solid var(--color-border-soft); }
.quick-replies { display: flex; flex-wrap: wrap; gap: 7px; margin-bottom: 9px; }
.quick-replies button {
  padding: 5px 11px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-pill);
  color: var(--color-text-secondary);
  background: var(--color-bg-subtle);
  font-size: 10px;
  cursor: pointer;
  transition: all var(--transition-fast);
}
.quick-replies button:hover { color: var(--color-primary); border-color: var(--color-primary-soft-2); background: var(--color-primary-soft); }
.input-row { display: flex; align-items: flex-end; gap: 10px; }
.input-row :deep(.el-textarea__inner) { font-size: var(--text-sm); }
.send-button { height: 54px; min-width: 92px; }
.system-tip {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 12px 14px;
  border-radius: var(--radius-md);
  color: var(--color-text-secondary);
  background: var(--color-bg-subtle);
  font-size: var(--text-xs);
}
.empty-panel { display: grid; place-items: center; padding: 24px; }

@media (max-width: 1000px) {
  .chat-layout { grid-template-columns: 1fr; min-height: auto; }
  .conversation-panel { border-right: 0; border-bottom: 1px solid var(--color-border-soft); max-height: 320px; }
  .chat-body { max-height: 420px; }
  .input-row { flex-direction: column; align-items: stretch; }
  .send-button { height: 38px; width: 100%; }
}
</style>
