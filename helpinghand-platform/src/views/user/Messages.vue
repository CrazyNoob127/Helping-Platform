<script setup lang="ts">
import { computed, defineAsyncComponent, nextTick, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { tList } from '@/i18n'
import { enumLabel } from '@/i18n/enums'
import { localizePerson } from '@/i18n/data'
import { currentLocale } from '@/i18n'
import {
  Search, Promotion, ChatDotRound, Bell, User, Tickets,
  Check, Refresh
} from '@element-plus/icons-vue'
import PageHeader from '../../components/common/PageHeader.vue'
import EmptyState from '../../components/common/EmptyState.vue'
import SupportEntry from '../../components/message/SupportEntry.vue'
import { useSupportStore } from '../../stores/support'
// 客服面板（含录音 / SSE 逻辑）懒加载，不拖慢消息页首屏
const SupportPanel = defineAsyncComponent(() => import('../../components/message/SupportPanel.vue'))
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
const { t } = useI18n()
const supportStore = useSupportStore()

const list = ref<LocalConversation[]>([])
const activeId = ref('')
const keyword = ref('')
const category = ref<'all' | ConversationType>('all')
const draft = ref('')
const chatBody = ref<HTMLElement | null>(null)

const categoryTabs = computed(() => [
  { key: 'all' as const, label: t('messages.catAll') },
  { key: 'task' as const, label: t('messages.catTask') },
  { key: 'system' as const, label: t('messages.catSystem') }
])

const quickReplyOptions = computed(() => tList<string>('messages.quickReplies'))

const filteredList = computed(() => {
  const key = keyword.value.trim()
  return list.value.filter((item) => {
    const matchCategory = category.value === 'all' || item.type === category.value
    const matchKeyword = !key
      || item.name.includes(key)
      || localizePerson(item.name).toLowerCase().includes(key.toLowerCase())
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

/** 后端会话里的「系统通知 / 平台公告」等分类标题与平台账号名属于 UI 文案，按语言映射；任务标题等 UGC 保留原文 */
const ENUM_TITLE_VALUES = new Set([
  '系统通知', '任务通知', '订单通知', '评价通知', '互助通知', '平台公告', '平台活动', '规则更新'
])
const SENDER_KEYS: Record<string, string> = {
  平台小助手: 'platformAssistant',
  运营团队: 'opsTeam'
}

function convTitle(item: LocalConversation) {
  return ENUM_TITLE_VALUES.has(item.taskTitle) ? enumLabel(item.taskTitle, 'msgType') : item.taskTitle
}

function convName(item: LocalConversation) {
  const key = SENDER_KEYS[item.name]
  return key ? t(`messages.${key}`) : localizePerson(item.name)
}

function conversationAria(item: LocalConversation) {
  return t('messages.convAria', {
    name: convName(item),
    task: convTitle(item),
    status: item.unread > 0 ? t('messages.unreadCount', { n: item.unread }) : t('messages.readAll'),
    time: item.updatedAt
  })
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

function showProfileUnavailable() {
  ElMessage.info(t('messages.profileUnavailable'))
}

async function sendMessage(text?: string) {
  const content = (text ?? draft.value).trim()
  if (!content) return
  if (!activeConversation.value) {
    ElMessage.warning(t('messages.toastSelect'))
    return
  }
  if (activeConversation.value.type === 'system') {
    ElMessage.info(t('messages.toastSystemNoReply'))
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
    ElMessage.error(error instanceof Error ? error.message : t('messages.toastSendFail'))
  }
}

async function markAllRead() {
  try {
    await markAllReadApi()
    list.value.forEach((item) => {
      item.unread = 0
    })
    ElMessage.success(t('messages.toastMarkAll'))
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('messages.toastFail'))
  }
}

async function loadMessages() {
  try {
    list.value = await fetchConversations()
    activeId.value = list.value[0]?.id ?? ''
    await nextTick()
    scrollToBottom()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('messages.toastLoadFail'))
  }
}

onMounted(() => {
  loadMessages()
  // 预取平台客服历史，让置顶入口能展示最后一条消息预览（失败不影响消息页）
  void supportStore.loadHistory()
})
// 系统通知 / 公告正文由后端按语言返回，切换语言后重新拉取一次保证中英一致
watch(currentLocale, () => {
  loadMessages()
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      :title="t('messages.title')"
      :description="t('messages.desc')"
      :breadcrumb="[{ label: t('nav.home'), to: '/home' }, { label: t('messages.title') }]"
    >
      <template #actions>
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" :aria-label="t('messages.markAllReadAria')" @click="markAllRead">
          <el-icon aria-hidden="true"><Check /></el-icon> {{ t('messages.markAllRead') }}
        </el-button>
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" :aria-label="t('messages.backAria')" @click="router.back()">
          <el-icon aria-hidden="true"><Refresh /></el-icon> {{ t('messages.back') }}
        </el-button>
      </template>
    </PageHeader>

    <section class="chat-layout" :aria-label="t('messages.layoutAria')">
      <aside class="conversation-panel" aria-labelledby="conversation-panel-title">
        <div class="panel-head">
          <div class="panel-title">
            <h2 id="conversation-panel-title">{{ t('messages.panelTitle') }}</h2>
            <span>{{ t('messages.unreadCount', { n: totalUnread }) }}</span>
          </div>
          <el-input
            v-model="keyword"
            class="ticket-input"
            clearable
            :placeholder="t('messages.searchPlaceholder')"
            :aria-label="t('messages.searchPlaceholder')"
            :prefix-icon="Search"
          />
        </div>

        <!-- 固定平台客服：置顶、不可删除，独立于搜索与分类筛选 -->
        <SupportEntry />

        <div class="category-row" role="group" :aria-label="t('messages.filterAria')">
          <button
            v-for="tab in categoryTabs"
            :key="tab.key"
            type="button"
            class="category-tab"
            :class="{ active: category === tab.key }"
            :aria-pressed="category === tab.key"
            @click="category = tab.key"
          >
            {{ tab.label }}
            <small aria-hidden="true">{{ countOf(tab.key) }}</small>
            <span class="sr-only">{{ t('messages.convCountSr', { n: countOf(tab.key) }) }}</span>
          </button>
        </div>

        <div class="conversation-list">
          <button
            v-for="item in filteredList"
            :key="item.id"
            type="button"
            class="conversation-item"
            :class="{ active: item.id === activeId, unread: item.unread > 0 }"
            :aria-current="item.id === activeId ? 'true' : undefined"
            :aria-label="conversationAria(item)"
            @click="selectConversation(item.id)"
          >
            <el-avatar :size="38" class="avatar-soft" aria-hidden="true">{{ item.avatar }}</el-avatar>
            <div class="conversation-info" aria-hidden="true">
              <div class="conversation-top">
                <strong>{{ convName(item) }}</strong>
                <time>{{ item.updatedAt }}</time>
              </div>
              <p>
                <el-icon aria-hidden="true"><component :is="item.type === 'system' ? Bell : Tickets" /></el-icon>
                {{ convTitle(item) }}
              </p>
              <span class="preview">{{ item.messages[item.messages.length - 1]?.text }}</span>
            </div>
            <span v-if="item.unread" class="unread-dot" aria-hidden="true">{{ item.unread }}</span>
          </button>

          <EmptyState
            v-if="!filteredList.length"
            size="sm"
            :title="t('messages.emptyMatchTitle')"
            :description="t('messages.emptyMatchDesc')"
            :icon="ChatDotRound"
          />
        </div>

        <div class="panel-foot">
          <span>{{ t('messages.footTask', { n: taskUnread }) }}</span>
          <span>{{ t('messages.footSystem', { n: systemUnread }) }}</span>
        </div>
      </aside>

      <section v-if="activeConversation" class="chat-panel" aria-labelledby="chat-panel-title">
        <h2 id="chat-panel-title" class="sr-only">{{ t('messages.chatTitleSr', { name: convName(activeConversation) }) }}</h2>
        <header class="chat-header">
          <div class="chat-user">
            <el-avatar :size="40" class="avatar-soft" aria-hidden="true">{{ activeConversation.avatar }}</el-avatar>
            <div>
              <strong>{{ convName(activeConversation) }}</strong>
              <span>
                <el-icon aria-hidden="true"><component :is="activeConversation.type === 'system' ? Bell : ChatDotRound" /></el-icon>
                {{ convTitle(activeConversation) }}
              </span>
            </div>
          </div>
          <div class="chat-actions">
            <el-tag size="small" effect="plain">{{ activeConversation.type === 'system' ? t('messages.tagSystem') : t('messages.tagTask') }}</el-tag>
            <el-button size="small" text :aria-label="t('messages.profileAria')" @click="showProfileUnavailable">
              <el-icon aria-hidden="true"><User /></el-icon> {{ t('messages.profile') }}
            </el-button>
          </div>
        </header>

        <div
          ref="chatBody"
          class="chat-body"
          role="log"
          tabindex="0"
          :aria-label="t('messages.chatLogAria', { name: convName(activeConversation) })"
        >
          <div
            v-for="message in activeConversation.messages"
            :key="message.id"
            class="message-row"
            :class="message.from === 'me' ? 'mine' : 'theirs'"
          >
            <el-avatar :size="30" class="message-avatar" :class="{ mine: message.from === 'me' }" aria-hidden="true">
              {{ message.from === 'me' ? t('messages.meAvatar') : activeConversation.avatar }}
            </el-avatar>
            <div class="bubble-wrap">
              <span class="sr-only">{{ message.from === 'me' ? t('messages.meSr') : t('messages.peerSr') }}</span>
              <div class="bubble">{{ message.text }}</div>
              <time>{{ message.time }}</time>
            </div>
          </div>
        </div>

        <footer class="chat-footer">
          <template v-if="activeConversation.type === 'task'">
            <div class="quick-replies" role="group" :aria-label="t('messages.quickRepliesAria')">
              <button
                v-for="reply in quickReplyOptions"
                :key="reply"
                type="button"
                :aria-label="t('messages.quickReplyAria', { text: reply })"
                @click="sendMessage(reply)"
              >{{ reply }}</button>
            </div>
            <div class="input-row">
              <el-input
                v-model="draft"
                type="textarea"
                :rows="2"
                resize="none"
                maxlength="200"
                :placeholder="t('messages.inputPlaceholder')"
                :aria-label="t('messages.inputAria')"
                @keydown.enter.exact.prevent="sendMessage()"
              />
              <el-button type="primary" class="send-button btn-sticker" :aria-label="t('messages.sendAria')" @click="sendMessage()">
                <el-icon aria-hidden="true"><Promotion /></el-icon> {{ t('messages.send') }}
              </el-button>
            </div>
          </template>
          <div v-else class="system-tip">
            <el-icon aria-hidden="true"><Bell /></el-icon>
            {{ t('messages.systemTip') }}
          </div>
        </footer>
      </section>

      <section v-else class="chat-panel empty-panel" :aria-label="t('messages.emptyPanelAria')">
        <EmptyState :title="t('messages.emptyPanelTitle')" :description="t('messages.emptyPanelDesc')" :icon="ChatDotRound" />
      </section>
    </section>

    <!-- 固定客服悬浮面板（桌面右下角 / 移动端全屏），首次打开才加载面板代码 -->
    <SupportPanel v-if="supportStore.touched" />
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
.panel-title span { color: var(--color-primary-dark); font-size: 11px; }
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
.category-tab small { color: var(--color-text-muted); font-family: var(--font-number); font-size: 11px; }
.category-tab:hover { color: var(--color-primary-dark); }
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
.conversation-top time { color: var(--color-text-placeholder); font-size: 11px; }
.conversation-info p {
  display: flex;
  align-items: center;
  gap: 4px;
  margin: 5px 0 3px;
  color: var(--color-text-muted);
  font-size: 11px;
}
.preview {
  display: block;
  overflow: hidden;
  color: var(--color-text-placeholder);
  font-size: 11px;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.conversation-item.unread .conversation-top strong { font-weight: var(--weight-bold); }
.conversation-item.unread .preview { color: var(--color-text-secondary); }
.unread-dot {
  position: absolute;
  top: 12px;
  right: 10px;
  min-width: 18px;
  height: 18px;
  display: grid;
  place-items: center;
  padding: 0 4px;
  border-radius: var(--radius-pill);
  color: #fff8ec;
  background: var(--color-danger);
  font-family: var(--font-number);
  font-size: 11px;
  font-weight: 700;
}
.panel-foot {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 14px;
  border-top: 1px solid var(--color-border-soft);
  color: var(--color-text-placeholder);
  font-size: 11px;
}

.chat-panel { display: flex; flex-direction: column; min-width: 0; min-height: 0; }
.chat-header { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 14px 20px; border-bottom: 1px solid var(--color-border-soft); }
.chat-user { display: flex; align-items: center; gap: 11px; }
.chat-user strong { display: block; color: var(--color-text-primary); font-size: var(--text-base); }
.chat-user span { display: flex; align-items: center; gap: 4px; margin-top: 3px; color: var(--color-text-muted); font-size: 11px; }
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
.bubble-wrap time { color: var(--color-text-placeholder); font-size: 11px; }

.chat-footer { padding: 12px 18px 16px; border-top: 1px solid var(--color-border-soft); }
.quick-replies { display: flex; flex-wrap: wrap; gap: 7px; margin-bottom: 9px; }
.quick-replies button {
  padding: 8px 12px;
  min-height: 36px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-pill);
  color: var(--color-text-secondary);
  background: var(--color-bg-subtle);
  font-size: 11px;
  cursor: pointer;
  transition: all var(--transition-fast);
}
.quick-replies button:hover { color: var(--color-primary-dark); border-color: var(--color-primary); background: var(--color-primary-soft); }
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
