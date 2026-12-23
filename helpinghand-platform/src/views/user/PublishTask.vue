<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import {
  Promotion, Location, Clock, Money, InfoFilled, ArrowLeft, MagicStick,
  Tickets, User, Check
} from '@element-plus/icons-vue'
import PageHeader from '../../components/common/PageHeader.vue'
import StatusTag from '../../components/common/StatusTag.vue'
import { categories } from '../../mock/home'
import { fetchCategories } from '../../api/task'
import { fetchAllSkills, fetchUsers } from '../../api/user'
import { useTaskStore } from '../../stores/task'
import { useUserStore } from '../../stores/user'

const router = useRouter()
const taskStore = useTaskStore()
const userStore = useUserStore()

const formRef = ref<FormInstance>()
const submitting = ref(false)

/* 分类 / 区域 / 技能 / 在线伙伴数均改为从数据库读取，后端不可用时回退到默认值 */
const categoryOptions = ref<string[]>(categories.map((item) => item.name))
const regionOptions = ref<string[]>(['阳光社区', '幸福花园', '星河社区', '翠湖苑', '蓝湾小区'])
const skillOptions = ref<string[]>(['代取快递', '搬运', '电脑维修', '宠物照看', '英语口语', '学习辅导', '陪诊取药', '摄影'])
const idleHelpers = ref<number | null>(null)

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
  skills: [] as string[]
})

const rules: FormRules = {
  title: [
    { required: true, message: '请填写任务标题', trigger: 'blur' },
    { min: 4, max: 40, message: '标题长度需在 4 - 40 个字符之间', trigger: 'blur' }
  ],
  category: [{ required: true, message: '请选择任务分类', trigger: 'change' }],
  region: [{ required: true, message: '请选择模拟任务区域', trigger: 'change' }],
  deadline: [{ required: true, message: '请选择期望完成时间', trigger: 'change' }],
  reward: [{ required: true, message: '请填写悬赏金额', trigger: 'change' }],
  description: [
    { required: true, message: '请补充任务描述', trigger: 'blur' },
    { min: 10, message: '描述至少 10 个字符，方便邻居判断是否适合', trigger: 'blur' }
  ]
}

const deadlineText = computed(() => {
  if (!form.deadline) return '待选择期望时间'
  const date = new Date(form.deadline.replace(/-/g, '/'))
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  const hour = String(date.getHours()).padStart(2, '0')
  const minute = String(date.getMinutes()).padStart(2, '0')
  return `${month}-${day} ${hour}:${minute} 前`
})

const previewTask = computed(() => ({
  title: form.title || '在这里显示你的悬赏标题',
  desc: form.description || '补充清楚任务内容、时间和注意事项，更容易被合适的伙伴接受。',
  category: form.category,
  reward: form.reward,
  location: form.address ? `${form.region} · ${form.address}` : form.region,
  deadline: deadlineText.value,
  urgency: form.urgency,
  skills: form.skills.length ? form.skills : [form.category]
}))

function fillTemplate() {
  form.title = '帮忙到社区驿站代取一个包裹'
  form.category = '生活帮助'
  form.region = '阳光社区'
  form.address = '3号楼'
  form.reward = 15
  form.urgency = '普通'
  form.description = '包裹不大但需要有人帮忙从社区驿站取回并放到 3 号楼一楼门口，取件码确认接单后发送。'
  form.skills = ['代取快递']
  const target = new Date(Date.now() + 4 * 60 * 60 * 1000)
  form.deadline = target.toISOString().slice(0, 16).replace('T', ' ')
  ElMessage.success('已填入示例内容，可直接修改后发布')
}

async function handleSubmit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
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
      tags: form.skills.length ? form.skills : [form.category]
    })
    ElMessage.success(`发布成功，任务编号 ${task.id}`)
    router.push({ path: '/my-tasks', query: { tab: 'published' } })
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '发布失败，请稍后重试')
  } finally {
    submitting.value = false
  }
}

function handleReset() {
  formRef.value?.resetFields()
  form.skills = []
  form.address = ''
  form.deadline = ''
}
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      title="发布悬赏"
      description="用一条清晰的悬赏令说明你的需求，平台会按区域、技能标签与信用评分推荐合适的互助伙伴。"
      :breadcrumb="[{ label: '首页', to: '/home' }, { label: '悬赏大厅', to: '/tasks' }, { label: '发布悬赏' }]"
    >
      <template #actions>
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" @click="router.push('/tasks')">
          <el-icon><ArrowLeft /></el-icon> 返回悬赏大厅
        </el-button>
      </template>
    </PageHeader>

    <div class="publish-layout">
      <section class="form-card">
        <div class="card-head">
          <div>
            <h2>悬赏信息</h2>
            <p>带 <i>*</i> 的为必填项，发布后可在「我的任务」中修改状态</p>
          </div>
          <el-button text type="primary" size="small" @click="fillTemplate">
            <el-icon><MagicStick /></el-icon> 填入示例
          </el-button>
        </div>

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" class="publish-form">
          <el-form-item label="任务标题" prop="title">
            <el-input v-model="form.title" size="large" maxlength="40" show-word-limit placeholder="一句话说明需要什么帮助，例如：帮忙代取一个快递" />
          </el-form-item>

          <div class="form-row">
            <el-form-item label="任务分类" prop="category">
              <el-select v-model="form.category" size="large" class="full">
                <el-option v-for="item in categoryOptions" :key="item" :label="item" :value="item" />
              </el-select>
            </el-form-item>
            <el-form-item label="悬赏金额（元）" prop="reward">
              <el-input-number v-model="form.reward" size="large" :min="5" :max="500" :step="5" class="full" />
            </el-form-item>
          </div>

          <div class="form-row">
            <el-form-item label="模拟任务区域" prop="region">
              <el-select v-model="form.region" size="large" class="full">
                <el-option v-for="region in regionOptions" :key="region" :label="region" :value="region" />
              </el-select>
            </el-form-item>
            <el-form-item label="详细地点（可选）">
              <el-input v-model="form.address" size="large" placeholder="例如：3号楼 · 一楼大厅" :prefix-icon="Location" />
            </el-form-item>
          </div>

          <div class="form-row">
            <el-form-item label="期望完成时间" prop="deadline">
              <el-date-picker
                v-model="form.deadline"
                type="datetime"
                size="large"
                class="full"
                placeholder="选择日期与时间"
                format="YYYY-MM-DD HH:mm"
                value-format="YYYY-MM-DD HH:mm"
                :prefix-icon="Clock"
              />
            </el-form-item>
            <el-form-item label="紧急程度">
              <el-radio-group v-model="form.urgency" size="large">
                <el-radio-button label="普通" value="普通" />
                <el-radio-button label="紧急" value="紧急" />
              </el-radio-group>
            </el-form-item>
          </div>

          <el-form-item label="任务描述" prop="description">
            <el-input
              v-model="form.description"
              type="textarea"
              :rows="5"
              maxlength="300"
              show-word-limit
              placeholder="描述任务内容、物品情况、注意事项等，信息越清楚越容易被接受"
            />
          </el-form-item>

          <el-form-item label="技能要求（可选，回车自定义）">
            <el-select
              v-model="form.skills"
              multiple
              filterable
              allow-create
              default-first-option
              size="large"
              class="full"
              placeholder="例如：代取快递、搬运、线上可做"
            >
              <el-option v-for="skill in skillOptions" :key="skill" :label="skill" :value="skill" />
            </el-select>
          </el-form-item>

          <div class="form-actions">
            <el-button size="large" @click="handleReset">重置</el-button>
            <el-button type="primary" size="large" class="btn-sticker" :loading="submitting" @click="handleSubmit">
              <el-icon><Promotion /></el-icon> 立即发布悬赏
            </el-button>
          </div>
        </el-form>
      </section>

      <aside class="side-column">
        <section class="preview-card">
          <div class="preview-head">
            <h3><el-icon><Tickets /></el-icon> 悬赏预览</h3>
            <span>用户在悬赏大厅看到的样子</span>
          </div>
          <div class="preview-task">
            <div class="preview-top">
              <el-tag size="small" effect="light">{{ previewTask.category }}</el-tag>
              <StatusTag :status="previewTask.urgency" :dot="false" />
            </div>
            <strong>{{ previewTask.title }}</strong>
            <p>{{ previewTask.desc }}</p>
            <div class="preview-meta">
              <span><el-icon><Location /></el-icon>{{ previewTask.location }}</span>
              <span><el-icon><Clock /></el-icon>{{ previewTask.deadline }}</span>
            </div>
            <div class="preview-tags">
              <el-tag v-for="skill in previewTask.skills" :key="skill" size="small" type="info" effect="plain">{{ skill }}</el-tag>
            </div>
            <div class="preview-foot">
              <div class="preview-publisher">
                <el-avatar :size="26" class="avatar-soft">{{ userStore.avatarText }}</el-avatar>
                <span>{{ userStore.displayName }}</span>
              </div>
              <div class="preview-reward"><el-icon><Money /></el-icon>¥{{ previewTask.reward }}</div>
            </div>
          </div>
        </section>

        <section class="tips-card">
          <h3><el-icon><InfoFilled /></el-icon> 发布小贴士</h3>
          <ul>
            <li><el-icon><Check /></el-icon>标题说清「帮什么忙」，避免只写“求帮忙”。</li>
            <li><el-icon><Check /></el-icon>悬赏金额与所需时间、体力相匹配，更容易被接受。</li>
            <li><el-icon><Check /></el-icon>线下见面建议选择公共场所，避免暴露门牌号细节。</li>
            <li><el-icon><Check /></el-icon>演示环境不涉及真实支付，悬赏金额仅作展示。</li>
          </ul>
        </section>

        <section class="capacity-card">
          <h3><el-icon><User /></el-icon> 当前可匹配伙伴</h3>
          <div class="capacity-row">
            <strong>{{ idleHelpers === null ? '—' : idleHelpers }}</strong>
            <span>位伙伴空闲可接单</span>
          </div>
          <p>📍 已按任务地点就近匹配附近邻居，发布后可在「智能匹配」查看推荐名单与匹配得分。</p>
        </section>
      </aside>
    </div>
  </div>
</template>

<style scoped lang="scss">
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
.preview-head span { color: var(--color-text-placeholder); font-size: 10px; }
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
.preview-meta { display: grid; gap: 6px; color: var(--color-text-muted); font-size: 10px; }
.preview-meta span { display: flex; align-items: center; gap: 5px; }
.preview-tags { display: flex; flex-wrap: wrap; gap: 5px; margin-top: 10px; }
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
</style>
