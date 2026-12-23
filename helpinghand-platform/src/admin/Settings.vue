<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Setting, Connection, Bell, Lock, Check, Key } from '@element-plus/icons-vue'
import PageHeader from '../components/common/PageHeader.vue'
import { changeAdminPassword, fetchConfig, saveConfig, type PlatformConfig } from '../api/admin'

/** 与后端 sys_config 的默认值保持一致 */
const DEFAULTS: PlatformConfig = {
  platformName: '搭把手',
  slogan: '有急难，身边帮',
  servicePhone: '400-820-1234',
  serviceEmail: 'support@dashou.demo',
  serviceTime: '09:00 - 21:00',
  weightDistance: '35',
  weightSkill: '30',
  weightRating: '15',
  weightCompleted: '10',
  weightIdle: '10',
  matchThreshold: '60',
  autoMatch: 'true',
  urgentFirst: 'true',
  messagePush: 'true',
  dailyReport: 'true',
  reviewAudit: 'false'
}

const form = reactive({
  platformName: DEFAULTS.platformName,
  slogan: DEFAULTS.slogan,
  servicePhone: DEFAULTS.servicePhone,
  serviceEmail: DEFAULTS.serviceEmail,
  serviceTime: DEFAULTS.serviceTime,
  weightDistance: 35,
  weightSkill: 30,
  weightRating: 15,
  weightCompleted: 10,
  weightIdle: 10,
  matchThreshold: 60,
  autoMatch: true,
  urgentFirst: true,
  reviewAudit: false,
  messagePush: true,
  dailyReport: true
})

const saving = ref(false)
const loading = ref(false)
const updatedAt = ref('')

const weightTotal = computed(
  () => form.weightDistance + form.weightSkill + form.weightRating + form.weightCompleted + form.weightIdle
)
const weightValid = computed(() => weightTotal.value === 100)

/** 后端返回的字符串配置写入表单 */
function applyConfig(config: PlatformConfig) {
  const text = (key: keyof typeof DEFAULTS) => config[key] ?? DEFAULTS[key]
  const num = (key: keyof typeof DEFAULTS) => Number(config[key] ?? DEFAULTS[key]) || 0
  const bool = (key: keyof typeof DEFAULTS) => (config[key] ?? DEFAULTS[key]) === 'true'

  form.platformName = text('platformName')
  form.slogan = text('slogan')
  form.servicePhone = text('servicePhone')
  form.serviceEmail = text('serviceEmail')
  form.serviceTime = text('serviceTime')
  form.weightDistance = num('weightDistance')
  form.weightSkill = num('weightSkill')
  form.weightRating = num('weightRating')
  form.weightCompleted = num('weightCompleted')
  form.weightIdle = num('weightIdle')
  form.matchThreshold = num('matchThreshold') || 60
  form.autoMatch = bool('autoMatch')
  form.urgentFirst = bool('urgentFirst')
  form.messagePush = bool('messagePush')
  form.dailyReport = bool('dailyReport')
  form.reviewAudit = bool('reviewAudit')
}

async function load() {
  loading.value = true
  try {
    const config = await fetchConfig()
    if (Object.keys(config).length) {
      applyConfig(config)
      updatedAt.value = new Date().toLocaleString('zh-CN', { hour12: false })
    }
  } catch {
    ElMessage.warning('配置读取失败，当前显示默认值')
  } finally {
    loading.value = false
  }
}

onMounted(load)

async function save() {
  if (!weightValid.value) {
    ElMessage.warning(`五维权重之和必须为 100%，当前为 ${weightTotal.value}%`)
    return
  }
  saving.value = true
  try {
    const payload: PlatformConfig = {
      platformName: form.platformName,
      slogan: form.slogan,
      servicePhone: form.servicePhone,
      serviceEmail: form.serviceEmail,
      serviceTime: form.serviceTime,
      weightDistance: String(form.weightDistance),
      weightSkill: String(form.weightSkill),
      weightRating: String(form.weightRating),
      weightCompleted: String(form.weightCompleted),
      weightIdle: String(form.weightIdle),
      matchThreshold: String(form.matchThreshold),
      autoMatch: String(form.autoMatch),
      urgentFirst: String(form.urgentFirst),
      messagePush: String(form.messagePush),
      dailyReport: String(form.dailyReport),
      reviewAudit: String(form.reviewAudit)
    }
    const saved = await saveConfig(payload)
    applyConfig(saved)
    updatedAt.value = new Date().toLocaleString('zh-CN', { hour12: false })
    ElMessage.success('设置已保存到数据库，智能匹配将按新权重运行')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '保存失败，请稍后重试')
  } finally {
    saving.value = false
  }
}

function reset() {
  applyConfig(DEFAULTS)
  ElMessage.info('已恢复默认参数，点击「保存设置」后写入数据库')
}

/* ===================== 修改管理员密码 ===================== */
const pwdVisible = ref(false)
const pwdSaving = ref(false)
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirm: '' })

function openPwd() {
  pwdForm.oldPassword = ''
  pwdForm.newPassword = ''
  pwdForm.confirm = ''
  pwdVisible.value = true
}

async function submitPassword() {
  if (!pwdForm.oldPassword || !pwdForm.newPassword) {
    ElMessage.warning('请填写原密码与新密码')
    return
  }
  if (pwdForm.newPassword.length < 6) {
    ElMessage.warning('新密码至少 6 位')
    return
  }
  if (pwdForm.newPassword !== pwdForm.confirm) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  pwdSaving.value = true
  try {
    await changeAdminPassword(pwdForm.oldPassword, pwdForm.newPassword)
    ElMessage.success('密码已更新，下次登录请使用新密码')
    pwdVisible.value = false
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '密码修改失败')
  } finally {
    pwdSaving.value = false
  }
}
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      title="系统设置"
      description="维护平台基础信息与智能匹配参数，配置项与后续 Java 配置中心一一对应。"
      :breadcrumb="[{ label: '管理端', to: '/admin/dashboard' }, { label: '系统设置' }]"
    >
      <template #actions>
        <el-button @click="reset">恢复默认</el-button>
        <el-button type="primary" :loading="saving" @click="save">
          <el-icon><Check /></el-icon> 保存设置
        </el-button>
      </template>
    </PageHeader>

    <div class="settings-grid">
      <section class="setting-card">
        <header class="setting-head">
          <span class="setting-icon"><el-icon><Setting /></el-icon></span>
          <div>
            <h3>平台基础信息</h3>
            <p>展示在用户端与管理端的品牌信息</p>
          </div>
        </header>
        <el-form label-position="top" class="setting-form">
          <el-form-item label="平台名称">
            <el-input v-model="form.platformName" maxlength="20" show-word-limit />
          </el-form-item>
          <el-form-item label="宣传语">
            <el-input v-model="form.slogan" maxlength="24" show-word-limit />
          </el-form-item>
          <div class="form-row">
            <el-form-item label="客服电话">
              <el-input v-model="form.servicePhone" />
            </el-form-item>
            <el-form-item label="服务时间">
              <el-input v-model="form.serviceTime" />
            </el-form-item>
          </div>
          <el-form-item label="客服邮箱">
            <el-input v-model="form.serviceEmail" />
          </el-form-item>
        </el-form>
      </section>

      <section class="setting-card">
        <header class="setting-head">
          <span class="setting-icon green"><el-icon><Connection /></el-icon></span>
          <div>
            <h3>智能匹配参数</h3>
            <p>五个维度权重之和需等于 100%，保存后算法即时生效</p>
          </div>
          <el-tag :type="weightValid ? 'success' : 'danger'" size="small" effect="light" class="weight-tag">
            合计 {{ weightTotal }}%
          </el-tag>
        </header>

        <div class="slider-block">
          <div class="slider-row">
            <label>模拟距离</label>
            <el-slider v-model="form.weightDistance" :min="0" :max="100" :step="5" show-stops />
            <span>{{ form.weightDistance }}%</span>
          </div>
          <div class="slider-row">
            <label>技能匹配</label>
            <el-slider v-model="form.weightSkill" :min="0" :max="100" :step="5" show-stops />
            <span>{{ form.weightSkill }}%</span>
          </div>
          <div class="slider-row">
            <label>用户评价</label>
            <el-slider v-model="form.weightRating" :min="0" :max="100" :step="5" show-stops />
            <span>{{ form.weightRating }}%</span>
          </div>
          <div class="slider-row">
            <label>历史完成率</label>
            <el-slider v-model="form.weightCompleted" :min="0" :max="100" :step="5" show-stops />
            <span>{{ form.weightCompleted }}%</span>
          </div>
          <div class="slider-row">
            <label>空闲状态</label>
            <el-slider v-model="form.weightIdle" :min="0" :max="100" :step="5" show-stops />
            <span>{{ form.weightIdle }}%</span>
          </div>
        </div>

        <div class="threshold-block">
          <div class="threshold-head">
            <span>推荐分数阈值</span>
            <strong>{{ form.matchThreshold }} 分</strong>
          </div>
          <el-slider v-model="form.matchThreshold" :min="50" :max="95" :step="1" />
          <p class="threshold-tip">得分低于阈值的候选用户不会作为推荐结果展示。</p>
        </div>

        <div class="switch-list">
          <div class="switch-row">
            <div><strong>自动匹配</strong><span>发布悬赏后自动触发一次智能匹配</span></div>
            <el-switch v-model="form.autoMatch" />
          </div>
          <div class="switch-row">
            <div><strong>紧急优先</strong><span>紧急任务在候选排序中优先展示</span></div>
            <el-switch v-model="form.urgentFirst" />
          </div>
        </div>
      </section>

      <section class="setting-card">
        <header class="setting-head">
          <span class="setting-icon orange"><el-icon><Bell /></el-icon></span>
          <div>
            <h3>消息与通知</h3>
            <p>控制运营通知与数据推送</p>
          </div>
        </header>
        <div class="switch-list">
          <div class="switch-row">
            <div><strong>站内消息推送</strong><span>任务状态变化时通知相关用户</span></div>
            <el-switch v-model="form.messagePush" />
          </div>
          <div class="switch-row">
            <div><strong>运营日报</strong><span>每日 09:00 汇总昨日平台数据</span></div>
            <el-switch v-model="form.dailyReport" />
          </div>
          <div class="switch-row">
            <div><strong>评价人工复核</strong><span>低于 3 星的评价进入人工核验队列</span></div>
            <el-switch v-model="form.reviewAudit" />
          </div>
        </div>
      </section>

      <section class="setting-card">
        <header class="setting-head">
          <span class="setting-icon purple"><el-icon><Lock /></el-icon></span>
          <div>
            <h3>安全与演示说明</h3>
            <p>当前为概念展示阶段</p>
          </div>
        </header>
        <ul class="notice-list">
          <li>仅使用账号密码登录，不开放注册、实名认证与第三方登录。</li>
          <li>不接入真实地图、GPS、支付、短信等外部服务，区域与距离均为模拟数据。</li>
          <li>配置保存在 MySQL 的 <code>sys_config</code> 表，保存后用户端与匹配算法立即使用新值。</li>
          <li>用户、任务、订单、评价、消息数据全部来自数据库，可在对应管理页直接查看。</li>
        </ul>
        <el-button class="security-btn" plain @click="openPwd">
          <el-icon><Key /></el-icon> 修改管理员密码
        </el-button>
        <p v-if="updatedAt" class="updated-at">最近加载时间：{{ updatedAt }}</p>
      </section>
    </div>

    <el-dialog v-model="pwdVisible" title="修改管理员密码" width="420px" append-to-body>
      <el-form label-position="top">
        <el-form-item label="原密码">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="请输入当前密码" />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="至少 6 位" />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input v-model="pwdForm.confirm" type="password" show-password placeholder="再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdSaving" @click="submitPassword">确认修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.settings-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 16px; }

.setting-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 20px 22px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
  background: #fff;
}
.setting-head { display: flex; align-items: center; gap: 12px; }
.setting-icon {
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  border-radius: var(--radius-md);
  color: var(--color-primary);
  background: var(--color-primary-soft);
  font-size: 18px;
  flex-shrink: 0;
}
.setting-icon.green { color: var(--color-success); background: var(--color-success-soft); }
.setting-icon.orange { color: var(--color-warning); background: var(--color-warning-soft); }
.setting-icon.purple { color: var(--color-purple); background: var(--color-purple-soft); }
.setting-head div { flex: 1; }
.setting-head h3 { margin: 0 0 4px; color: var(--color-text-primary); font-size: var(--text-md); }
.setting-head p { margin: 0; color: var(--color-text-muted); font-size: var(--text-xs); }
.weight-tag { flex-shrink: 0; }

.setting-form :deep(.el-form-item) { margin-bottom: 14px; }
.form-row { display: grid; grid-template-columns: repeat(2, 1fr); gap: 12px; }

.slider-block { display: grid; gap: 4px; }
.slider-row { display: grid; grid-template-columns: 72px 1fr 44px; align-items: center; gap: 14px; }
.slider-row label { color: var(--color-text-secondary); font-size: var(--text-sm); }
.slider-row span { color: var(--color-primary); font-family: var(--font-number); font-size: var(--text-sm); font-weight: 700; text-align: right; }

.threshold-block { padding: 14px 16px; border-radius: var(--radius-md); background: var(--color-bg-subtle); }
.threshold-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 2px; }
.threshold-head span { color: var(--color-text-secondary); font-size: var(--text-sm); }
.threshold-head strong { color: var(--color-primary); font-family: var(--font-number); font-size: var(--text-base); }
.threshold-tip { margin: 0; color: var(--color-text-muted); font-size: 10px; }

.switch-list { display: grid; gap: 4px; }
.switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 0;
  border-bottom: 1px dashed var(--color-border-light);
}
.switch-row:last-child { border-bottom: none; }
.switch-row div { display: grid; gap: 3px; }
.switch-row strong { color: var(--color-text-primary); font-size: var(--text-sm); }
.switch-row span { color: var(--color-text-muted); font-size: 10px; }

.notice-list { display: grid; gap: 10px; margin: 0; padding: 0; list-style: none; }
.notice-list li {
  position: relative;
  padding-left: 14px;
  color: var(--color-text-secondary);
  font-size: var(--text-xs);
  line-height: 1.8;
}
.notice-list li::before {
  content: '';
  position: absolute;
  top: 8px;
  left: 0;
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--color-primary-light);
}
.security-btn { align-self: flex-start; }
.updated-at { margin: 0; color: var(--color-text-muted); font-size: 10px; }

@media (max-width: 1180px) {
  .settings-grid { grid-template-columns: 1fr; }
  .form-row { grid-template-columns: 1fr; }
}
</style>
