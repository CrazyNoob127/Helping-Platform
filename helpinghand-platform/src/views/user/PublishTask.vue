<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { tList } from '@/i18n'
import {
  Promotion, Location, Clock, Money, InfoFilled, ArrowLeft, MagicStick,
  Tickets, User, Check
} from '@element-plus/icons-vue'
import PageHeader from '../../components/common/PageHeader.vue'
import StatusTag from '../../components/common/StatusTag.vue'
import LangTagInput from '../../components/common/LangTagInput.vue'
import LangTags from '../../components/common/LangTags.vue'
import LangRecognizer from '../../components/reward/LangRecognizer.vue'
import { MAX_LANG_TAGS, MAX_LANG_TAG_LENGTH, validateLangTag } from '../../utils/lang-tags'
import { categories } from '../../mock/home'
import { fetchCategories } from '../../api/task'
import { fetchAllSkills, fetchUsers } from '../../api/user'
import { useTaskStore } from '../../stores/task'
import { useUserStore } from '../../stores/user'
import { resetFormItemErrors, syncFormItemErrors } from '../../utils/a11y'
import { enumLabel } from '../../i18n/enums'
import { currentLocale } from '../../i18n'
import { localizeLocation, localizePerson, localizeRegion, localizeSkill } from '../../i18n/data'
import { formatNumber } from '../../utils/locale-format'

const router = useRouter()
const taskStore = useTaskStore()
const userStore = useUserStore()
const { t } = useI18n()

const formRef = ref<FormInstance>()
const formWrapRef = ref<HTMLElement | null>(null)
const submitting = ref(false)
/** 错误汇总：存 key + 参数，语言切换后自动重新翻译 */
const errorState = reactive<{ key: string; params: Record<string, unknown> }>({ key: '', params: {} })
const errorSummary = computed(() => (errorState.key ? t(errorState.key, errorState.params) : ''))

/* 分类 / 区域 / 技能 / 在线伙伴数均改为从数据库读取，后端不可用时回退到默认值 */
const categoryOptions = ref<string[]>(categories.map((item) => item.name))
const regionOptions = ref<string[]>(['阳光社区', '幸福花园', '星河社区', '翠湖苑', '蓝湾小区'])
const skillOptions = ref<string[]>(['代取快递', '搬运', '电脑维修', '宠物照看', '英语口语', '学习辅导', '陪诊取药', '摄影'])
const idleHelpers = ref<number | null>(null)
/** 沟通语言快捷建议：跟随当前语言，点击后按原文写入用户标签 */
const langSuggestions = computed(() => tList<string>('langTag.suggestions'))
/** 语种识别组件的 key：表单重置时自增，清空识别结果与录音引用 */
const recognizerKey = ref(0)

/**
 * 语种识别成功后的建议标签：仅在合法、不重复、未超上限时自动追加；
 * 写入后仍由 LangTagInput 管理，用户可自由删除 / 修改 / 继续新增。
 */
function handleLangSuggested(payload: { tag: string; languageCode: string; languageName: string }) {
  const tag = payload.tag
  if (!tag) return
  const issue = validateLangTag(tag, form.langTags, MAX_LANG_TAGS, MAX_LANG_TAG_LENGTH)
  if (!issue) {
    form.langTags = [...form.langTags, tag]
    ElMessage.success(t('lid.suggested', { tag }))
    return
  }
  if (issue === 'duplicate') ElMessage.info(t('lid.suggestDuplicate', { tag }))
  else if (issue === 'limit') ElMessage.warning(t('lid.suggestLimit', { tag, max: MAX_LANG_TAGS }))
  else if (issue === 'tooLong') ElMessage.warning(t('lid.suggestTooLong', { tag, max: MAX_LANG_TAG_LENGTH }))
}

onMounted(async () => {
  try {
    const list = await fetchCategories()
    if (list.length) categoryOptions.value = list.map((item) => item.name)
  } catch {
    // 保留默认分类
  }
  try {
    const skills = await fetchAllSkills()
    if (skills.length) skillOptions.value = skills
  } catch {
    // 保留默认技能
  }
  try {
    const users = await fetchUsers()
    const communities = [...new Set(users.map((user) => user.community).filter(Boolean))]
    if (communities.length) regionOptions.value = communities
    idleHelpers.value = users.filter(
      (user) => (user as unknown as { idleStatus?: string }).idleStatus === '空闲'
    ).length
  } catch {
    // 保留默认区域
  }
})

const form = reactive({
  title: '',
  category: '生活帮助',
  region: '阳光社区',
  address: '',
  deadline: '',
  reward: 30,
  urgency: '普通' as '普通' | '紧急',
  description: '',
  skills: [] as string[],
  langTags: [] as string[]
})

// 校验文案用 computed 生成，切换语言后规则提示同步更新
const rules = computed<FormRules>(() => ({
  title: [
    { required: true, message: t('publish.validateTitleRequired'), trigger: 'blur' },
    { min: 4, max: 40, message: t('publish.validateTitleLength'), trigger: 'blur' }
  ],
  category: [{ required: true, message: t('publish.validateCategory'), trigger: 'change' }],
  region: [{ required: true, message: t('publish.validateRegion'), trigger: 'change' }],
  deadline: [{ required: true, message: t('publish.validateDeadline'), trigger: 'change' }],
  reward: [{ required: true, message: t('publish.validateReward'), trigger: 'change' }],
  description: [
    { required: true, message: t('publish.validateDescRequired'), trigger: 'blur' },
    { min: 10, message: t('publish.validateDescMin'), trigger: 'blur' }
  ]
}))

const deadlineText = computed(() => {
  if (!form.deadline) return t('publish.deadlineEmpty')
  const date = new Date(form.deadline.replace(/-/g, '/'))
  const time = new Intl.DateTimeFormat(currentLocale.value === 'en-US' ? 'en-US' : 'zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false
  }).format(date)
  return t('publish.deadlineBefore', { time })
})

const previewTask = computed(() => ({
  title: form.title || t('publish.previewTitlePlaceholder'),
  desc: form.description || t('publish.previewDescPlaceholder'),
  category: enumLabel(form.category, 'category'),
  reward: form.reward,
  location: form.address ? `${form.region} · ${form.address}` : form.region,
  deadline: deadlineText.value,
  urgency: form.urgency,
  skills: form.skills.length ? form.skills : [enumLabel(form.category, 'category')],
  langTags: form.langTags
}))

const rewardText = computed(() =>
  currentLocale.value === 'en-US' ? `CNY ${formatNumber(previewTask.value.reward)}` : `¥${formatNumber(previewTask.value.reward)}`
)

function fillTemplate() {
  form.title = t('publish.sampleTitle')
  form.category = '生活帮助'
  form.region = '阳光社区'
  form.address = t('publish.sampleAddress')
  form.reward = 15
  form.urgency = '普通'
  form.description = t('publish.sampleDesc')
  form.skills = ['代取快递']
  form.langTags = [currentLocale.value === 'en-US' ? 'Chinese' : '中文']
  const target = new Date(Date.now() + 4 * 60 * 60 * 1000)
  form.deadline = target.toISOString().slice(0, 16).replace('T', ' ')
  ElMessage.success(t('publish.filledSample'))
}

async function handleSubmit() {
  if (!formRef.value) return
  errorState.key = ''
  resetFormItemErrors(formWrapRef.value)
  try {
    await formRef.value.validate()
  } catch {
    // 校验失败：把错误状态同步给读屏，并把焦点送到第一个出错的控件
    await nextTick()
    errorState.key = 'publish.errorRequired'
    const firstInvalid = syncFormItemErrors(formWrapRef.value)
    firstInvalid?.focus()
    return
  }
  submitting.value = true
  try {
    const task = await taskStore.publishTask({
      title: form.title.trim(),
      category: form.category,
      reward: form.reward,
      deadline: deadlineText.value,
      location: previewTask.value.location,
      urgency: form.urgency,
      description: form.description.trim(),
      tags: form.skills.length ? form.skills : [form.category],
      langTags: [...form.langTags]
    })
    ElMessage.success(t('publish.success', { id: task.id }))
    router.push({ path: '/my-tasks', query: { tab: 'published' } })
  } catch (error) {
    const detail = error instanceof Error ? error.message : t('publish.errorRetry')
    // 后端提示已按 Accept-Language 本地化，这里作为参数嵌入汇总文案
    errorState.key = 'publish.failedPrefix'
    errorState.params = { detail }
    ElMessage.error(error instanceof Error ? error.message : t('publish.publishFailed'))
  } finally {
    submitting.value = false
  }
}

function handleReset() {
  formRef.value?.resetFields()
  form.skills = []
  form.langTags = []
  form.address = ''
  form.deadline = ''
  recognizerKey.value += 1
  errorState.key = ''
  resetFormItemErrors(formWrapRef.value)
}
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      :title="t('publish.title')"
      :description="t('publish.desc')"
      :breadcrumb="[
        { label: t('nav.home'), to: '/home' },
        { label: t('nav.hall'), to: '/tasks' },
        { label: t('publish.title') }
      ]"
    >
      <template #actions>
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" :aria-label="t('publish.backAria')" @click="router.push('/tasks')">
          <el-icon aria-hidden="true"><ArrowLeft /></el-icon> {{ t('publish.backToHall') }}
        </el-button>
      </template>
    </PageHeader>

    <div class="publish-layout">
      <section class="form-card" aria-labelledby="publish-form-title">
        <div class="card-head">
          <div>
            <h2 id="publish-form-title">{{ t('publish.formTitle') }}</h2>
            <p>
              {{ t('publish.formDescBefore') }} <i aria-hidden="true">*</i><span class="sr-only">{{ t('publish.formDescStar') }}</span> {{ t('publish.formDescAfter') }}
            </p>
          </div>
          <el-button text type="primary" size="small" :aria-label="t('publish.fillSampleAria')" @click="fillTemplate">
            <el-icon aria-hidden="true"><MagicStick /></el-icon> {{ t('publish.fillSample') }}
          </el-button>
        </div>

        <p v-if="errorSummary" class="form-error-summary" role="alert" tabindex="-1">
          {{ errorSummary }}
        </p>

        <div ref="formWrapRef">
        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          class="publish-form"
          :aria-busy="submitting"
          :aria-label="t('publish.formAria')"
        >
          <el-form-item :label="t('publish.fieldTitle')" prop="title">
            <el-input
              v-model="form.title"
              size="large"
              maxlength="40"
              show-word-limit
              required
              aria-required="true"
              :placeholder="t('publish.titlePlaceholder')"
            />
          </el-form-item>

          <div class="form-row">
            <el-form-item :label="t('publish.fieldCategory')" prop="category">
              <el-select v-model="form.category" size="large" class="full" :aria-label="t('publish.fieldCategory')" aria-required="true">
                <el-option v-for="item in categoryOptions" :key="item" :label="enumLabel(item, 'category')" :value="item" />
              </el-select>
            </el-form-item>
            <el-form-item :label="t('publish.fieldReward')" prop="reward">
              <el-input-number v-model="form.reward" size="large" :min="5" :max="500" :step="5" class="full" :aria-label="t('publish.fieldReward')" aria-required="true" />
            </el-form-item>
          </div>

          <div class="form-row">
            <el-form-item :label="t('publish.fieldRegion')" prop="region">
              <el-select v-model="form.region" size="large" class="full" :aria-label="t('publish.fieldRegion')" aria-required="true">
                <el-option v-for="region in regionOptions" :key="region" :label="localizeRegion(region)" :value="region" />
              </el-select>
            </el-form-item>
            <el-form-item :label="t('publish.fieldAddress')">
              <el-input
                v-model="form.address"
                size="large"
                :aria-label="t('publish.fieldAddress')"
                :placeholder="t('publish.addressPlaceholder')"
                :prefix-icon="Location"
              />
            </el-form-item>
          </div>

          <div class="form-row">
            <el-form-item :label="t('publish.fieldDeadline')" prop="deadline">
              <el-date-picker
                v-model="form.deadline"
                type="datetime"
                size="large"
                class="full"
                :aria-label="t('publish.fieldDeadline')"
                aria-required="true"
                :placeholder="t('publish.deadlinePlaceholder')"
                format="YYYY-MM-DD HH:mm"
                value-format="YYYY-MM-DD HH:mm"
                :prefix-icon="Clock"
              />
            </el-form-item>
            <el-form-item :label="t('publish.fieldUrgency')">
              <el-radio-group v-model="form.urgency" size="large" :aria-label="t('publish.fieldUrgency')">
                <el-radio-button :label="enumLabel('普通', 'urgency')" value="普通" />
                <el-radio-button :label="enumLabel('紧急', 'urgency')" value="紧急" />
              </el-radio-group>
            </el-form-item>
          </div>

          <el-form-item :label="t('publish.fieldDesc')" prop="description">
            <el-input
              v-model="form.description"
              type="textarea"
              :rows="5"
              maxlength="300"
              show-word-limit
              required
              aria-required="true"
              :placeholder="t('publish.descPlaceholder')"
            />
          </el-form-item>

          <el-form-item :label="t('publish.fieldSkills')">
            <el-select
              v-model="form.skills"
              multiple
              filterable
              allow-create
              default-first-option
              size="large"
              class="full"
              :aria-label="t('publish.fieldSkills')"
              :placeholder="t('publish.skillsPlaceholder')"
            >
              <el-option v-for="skill in skillOptions" :key="skill" :label="localizeSkill(skill)" :value="skill" />
            </el-select>
          </el-form-item>

          <!-- 语种识别：文本 / 录音 → 本地 FunASR + LID → 识别结果便签 + 自动建议沟通语言标签 -->
          <LangRecognizer :key="recognizerKey" @suggest="handleLangSuggested" />

          <el-form-item :label="t('publish.fieldLangTags')">
            <LangTagInput
              v-model="form.langTags"
              input-id="publish-lang-tags"
              :suggestions="langSuggestions"
              :aria-label="t('publish.fieldLangTags')"
            />
          </el-form-item>

          <div class="form-actions">
            <el-button size="large" :aria-label="t('publish.resetAria')" @click="handleReset">{{ t('publish.reset') }}</el-button>
            <el-button
              type="primary"
              size="large"
              class="btn-sticker"
              :loading="submitting"
              :aria-busy="submitting"
              :aria-label="t('publish.submitAria')"
              @click="handleSubmit"
            >
              <el-icon aria-hidden="true"><Promotion /></el-icon>
              {{ submitting ? t('publish.submitting') : t('publish.submit') }}
              <span v-if="submitting" class="sr-only">{{ t('publish.submittingSr') }}</span>
            </el-button>
          </div>
        </el-form>
        </div>
      </section>

      <aside class="side-column" :aria-label="t('publish.sideAria')">
        <section class="preview-card" aria-labelledby="preview-card-title">
          <div class="preview-head">
            <h3 id="preview-card-title"><el-icon aria-hidden="true"><Tickets /></el-icon> {{ t('publish.previewTitle') }}</h3>
            <span>{{ t('publish.previewSub') }}</span>
          </div>
          <div class="preview-task">
            <div class="preview-top">
              <el-tag size="small" effect="light">{{ previewTask.category }}</el-tag>
              <StatusTag :status="previewTask.urgency" :dot="false" :prefix="t('task.urgencyPrefix')" />
            </div>
            <strong>{{ previewTask.title }}</strong>
            <p>{{ previewTask.desc }}</p>
            <div class="preview-meta">
              <span><el-icon aria-hidden="true"><Location /></el-icon><span class="sr-only">{{ t('publish.locationPrefix') }}</span>{{ localizeLocation(previewTask.location) }}</span>
              <span><el-icon aria-hidden="true"><Clock /></el-icon><span class="sr-only">{{ t('publish.deadlinePrefix') }}</span>{{ previewTask.deadline }}</span>
            </div>
            <div class="preview-tags">
              <el-tag v-for="skill in previewTask.skills" :key="skill" size="small" type="info" effect="plain">{{ localizeSkill(skill) }}</el-tag>
            </div>
            <div class="preview-langs">
              <span class="preview-lang-label">{{ t('publish.previewLangLabel') }}</span>
              <LangTags :tags="previewTask.langTags" :max="3" show-empty size="xs" />
            </div>
            <div class="preview-foot">
              <div class="preview-publisher">
                <el-avatar :size="26" class="avatar-soft" aria-hidden="true">{{ userStore.avatarText }}</el-avatar>
                <span>{{ localizePerson(userStore.displayName) }}</span>
              </div>
              <div class="preview-reward">
                <el-icon aria-hidden="true"><Money /></el-icon><span class="sr-only">{{ t('publish.rewardPrefix') }}</span>{{ rewardText }}
              </div>
            </div>
          </div>
        </section>

        <section class="tips-card" aria-labelledby="publish-tips-title">
          <h3 id="publish-tips-title"><el-icon aria-hidden="true"><InfoFilled /></el-icon> {{ t('publish.tipsTitle') }}</h3>
          <ul>
            <li v-for="tip in (tList<string>('publish.tips'))" :key="tip">
              <el-icon aria-hidden="true"><Check /></el-icon>{{ tip }}
            </li>
          </ul>
        </section>

        <section class="capacity-card" aria-labelledby="capacity-card-title">
          <h3 id="capacity-card-title"><el-icon aria-hidden="true"><User /></el-icon> {{ t('publish.capacityTitle') }}</h3>
          <div class="capacity-row">
            <strong>{{ idleHelpers === null ? '—' : idleHelpers }}</strong>
            <span>{{ t('publish.capacityUnit') }}</span>
          </div>
          <p><span aria-hidden="true">📍 </span>{{ t('publish.capacityDesc') }}</p>
        </section>
      </aside>
    </div>
  </div>
</template>

<style scoped lang="scss">
html[lang='en-US'] :deep(.el-form-item__label) {
  letter-spacing: 0;
}

html[lang='en-US'] .card-head p {
  line-height: 1.6;
}

.publish-layout { display: grid; grid-template-columns: minmax(0, 1.55fr) minmax(300px, 0.85fr); gap: 18px; align-items: start; }
.form-card { position: relative; padding: 22px 24px 24px; border: 1.5px solid #e3d2b4; border-radius: 16px; background: linear-gradient(170deg, #fffdf7, #fbf3e2); box-shadow: var(--shadow-paper); }
.form-card::before {
  content: ""; position: absolute; top: -11px; left: 34px; width: 88px; height: 22px;
  background: repeating-linear-gradient(45deg, rgba(232, 168, 56, 0.5) 0 6px, rgba(232, 168, 56, 0.3) 6px 12px);
  border-left: 1px dashed rgba(122, 74, 32, 0.25); border-right: 1px dashed rgba(122, 74, 32, 0.25);
  transform: rotate(-4deg); box-shadow: 0 3px 7px rgba(74, 45, 22, 0.15);
}
.card-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; padding-bottom: 16px; border-bottom: 1.5px dashed #e0c9a4; }
.card-head h2 { margin: 0; color: var(--color-text-primary); font-family: var(--font-slogan); font-size: var(--text-lg); font-weight: 900; }
.card-head p { margin: 6px 0 0; color: var(--color-text-muted); font-size: var(--text-xs); }
.card-head p i { color: var(--color-danger); font-style: normal; }
.form-error-summary {
  margin: 14px 0 0;
  padding: 11px 14px;
  border: 1.5px solid var(--color-danger);
  border-left-width: 5px;
  border-radius: 10px;
  color: #8f3225;
  background: var(--color-danger-soft);
  font-size: var(--text-sm);
  font-weight: 700;
  line-height: 1.7;
}
.publish-form { margin-top: 18px; }
.publish-form :deep(.el-input__wrapper),
.publish-form :deep(.el-textarea__inner),
.publish-form :deep(.el-select__wrapper) {
  background: #fdf6e7;
  border-radius: 10px;
  box-shadow: 0 0 0 1.5px #e0c9a4 inset;
}
.publish-form :deep(.el-input__wrapper.is-focus),
.publish-form :deep(.el-select__wrapper.is-focused) {
  box-shadow: 0 0 0 1.5px #d45832 inset, 0 0 0 3px rgba(212, 88, 50, 0.14);
}
.form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }
.full { width: 100%; }
.form-actions { display: flex; justify-content: flex-end; gap: 12px; margin-top: 4px; }
.form-actions .el-button--primary { min-width: 150px; }

.side-column { display: grid; gap: 14px; position: sticky; top: 90px; }
.preview-card, .tips-card, .capacity-card {
  position: relative;
  padding: 18px 20px;
  border: 1.5px solid #e3d2b4;
  border-radius: 16px;
  background: linear-gradient(170deg, #fffdf7, #fbf3e2);
  box-shadow: var(--shadow-sm);
}
.preview-head { display: flex; align-items: baseline; justify-content: space-between; gap: 8px; margin-bottom: 12px; }
.preview-head h3, .tips-card h3, .capacity-card h3 {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  color: var(--color-text-primary);
  font-size: var(--text-base);
}
.preview-head span { color: var(--color-text-muted); font-size: 11px; }
.preview-task { padding: 15px; border: 1.5px dashed #d8c39e; border-radius: 12px; background: #fdf6e7; }
.preview-top { display: flex; gap: 7px; margin-bottom: 10px; }
.preview-task > strong { display: block; color: var(--color-text-primary); font-size: var(--text-base); line-height: 1.55; }
.preview-task > p {
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  margin: 7px 0 11px;
  overflow: hidden;
  color: var(--color-text-muted);
  font-size: var(--text-xs);
  line-height: 1.75;
}
.preview-meta { display: grid; gap: 6px; color: var(--color-text-muted); font-size: 11px; }
.preview-meta span { display: flex; align-items: center; gap: 5px; }
.preview-tags { display: flex; flex-wrap: wrap; gap: 5px; margin-top: 10px; }
.preview-langs { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; margin-top: 9px; min-width: 0; }
.preview-lang-label { color: var(--color-text-muted); font-size: 11px; font-weight: 700; white-space: nowrap; }
.preview-foot { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-top: 13px; padding-top: 12px; border-top: 1px solid var(--color-border-soft); }
.preview-publisher { display: flex; align-items: center; gap: 7px; color: var(--color-text-secondary); font-size: var(--text-xs); }
.preview-reward {
  display: flex;
  align-items: center;
  gap: 3px;
  color: var(--color-primary-dark);
  font-family: var(--font-data);
  font-size: var(--text-lg);
  font-weight: 800;
}
.preview-reward .el-icon { font-size: 13px; }

.tips-card h3 .el-icon { color: #6f7d4e; }
.tips-card ul { display: grid; gap: 8px; margin: 12px 0 0; padding: 0; list-style: none; }
.tips-card li { display: flex; align-items: flex-start; gap: 6px; color: var(--color-text-secondary); font-size: var(--text-xs); line-height: 1.7; }
.tips-card li .el-icon { margin-top: 3px; color: var(--color-success); font-size: 11px; flex-shrink: 0; }

.capacity-card { overflow: hidden; }
.capacity-card::before {
  content: ""; position: absolute; right: -34px; top: -34px; width: 128px; height: 128px; border-radius: 50%;
  border: 1.5px dashed rgba(184, 74, 57, 0.35);
  box-shadow: 0 0 0 15px rgba(184, 74, 57, 0.06), 0 0 0 30px rgba(184, 74, 57, 0.04);
  pointer-events: none;
}
.capacity-card h3 .el-icon { color: var(--color-primary); }
.capacity-row { position: relative; display: flex; align-items: baseline; gap: 8px; margin: 12px 0 8px; }
.capacity-row strong { color: var(--color-primary); font-family: var(--font-data); font-size: var(--text-2xl); }
.capacity-row span { color: var(--color-text-secondary); font-size: var(--text-xs); }
.capacity-card p { margin: 0; color: var(--color-text-muted); font-size: var(--text-xs); line-height: 1.7; }

@media (max-width: 1180px) {
  .publish-layout { grid-template-columns: 1fr; }
  .side-column { position: static; grid-template-columns: 1fr 1fr; }
  .preview-card { grid-row: span 2; }
}
@media (max-width: 900px) {
  .form-row { grid-template-columns: 1fr; }
  .side-column { grid-template-columns: 1fr; }
  .preview-card { grid-row: auto; }
  .form-card { padding: 18px 16px; }
}
/* 移动端：表单控件占满宽度、提交按钮全宽放在表单末尾、长内容可换行 */
@media (max-width: 768px) {
  .form-card { padding: 16px 12px; }
  .publish-form :deep(.el-form-item) { min-width: 0; }
  .publish-form :deep(.el-form-item__label) { line-height: 1.5; }
  .publish-form :deep(.el-date-editor.el-input),
  .publish-form :deep(.el-date-editor.el-input__wrapper),
  .publish-form :deep(.el-input-number) { width: 100% !important; }
  .publish-form :deep(.el-radio-group) { flex-wrap: wrap; }
  .preview-card, .tips-card, .capacity-card { padding: 14px 12px; overflow-wrap: anywhere; }
  .preview-head { flex-wrap: wrap; }
  .preview-foot { flex-wrap: wrap; }
  .preview-publisher { min-width: 0; overflow-wrap: anywhere; }
  .preview-lang-label { white-space: normal; }
  .form-actions {
    flex-direction: column;
    align-items: stretch;
    gap: 10px;
  }
  .form-actions .el-button {
    width: 100%;
    min-height: 48px;
    margin-left: 0 !important;
    white-space: normal;
  }
  .form-actions .el-button--primary { min-width: 0; }
}
</style>
