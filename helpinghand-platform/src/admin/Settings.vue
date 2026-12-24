<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { Setting, Connection, Bell, Lock, Check, Key } from '@element-plus/icons-vue'
import PageHeader from '../components/common/PageHeader.vue'
import { changeAdminPassword, fetchConfig, saveConfig, type PlatformConfig } from '../api/admin'
import { formatDateTime } from '../utils/locale-format'

const { t } = useI18n()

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
  platformName: DEFAULTS.platformName as string,
  slogan: DEFAULTS.slogan as string,
  servicePhone: DEFAULTS.servicePhone as string,
  serviceEmail: DEFAULTS.serviceEmail as string,
  serviceTime: DEFAULTS.serviceTime as string,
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

function stamp() {
  updatedAt.value = formatDateTime(new Date())
}

async function load() {
  loading.value = true
  try {
    const config = await fetchConfig()
    if (Object.keys(config).length) {
      applyConfig(config)
      stamp()
    }
  } catch {
    ElMessage.warning(t('adminSettings.toastLoadFail'))
  } finally {
    loading.value = false
  }
}

onMounted(load)

async function save() {
  if (!weightValid.value) {
    ElMessage.warning(t('adminSettings.toastWeightInvalid', { n: weightTotal.value }))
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
    stamp()
    ElMessage.success(t('adminSettings.toastSave'))
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('adminSettings.toastSaveFail'))
  } finally {
    saving.value = false
  }
}

function reset() {
  applyConfig(DEFAULTS)
  ElMessage.info(t('adminSettings.toastReset'))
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
    ElMessage.warning(t('adminSettings.toastPwdEmpty'))
    return
  }
  if (pwdForm.newPassword.length < 6) {
    ElMessage.warning(t('adminSettings.toastPwdShort'))
    return
  }
  if (pwdForm.newPassword !== pwdForm.confirm) {
    ElMessage.warning(t('adminSettings.toastPwdMismatch'))
    return
  }
  pwdSaving.value = true
  try {
    await changeAdminPassword(pwdForm.oldPassword, pwdForm.newPassword)
    ElMessage.success(t('adminSettings.toastPwdSaved'))
    pwdVisible.value = false
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('adminSettings.toastPwdFail'))
  } finally {
    pwdSaving.value = false
  }
}
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      :title="t('adminSettings.title')"
      :description="t('adminSettings.desc')"
      :breadcrumb="[{ label: t('adminDashboard.breadcrumbAdmin'), to: '/admin/dashboard' }, { label: t('adminSettings.title') }]"
    >
      <template #actions>
        <el-button @click="reset">{{ t('adminSettings.resetDefault') }}</el-button>
        <el-button type="primary" :loading="saving" @click="save">
          <el-icon><Check /></el-icon> {{ t('adminSettings.save') }}
        </el-button>
      </template>
    </PageHeader>

    <div class="settings-grid">
      <section class="setting-card">
        <header class="setting-head">
          <span class="setting-icon"><el-icon><Setting /></el-icon></span>
          <div>
            <h3>{{ t('adminSettings.brandTitle') }}</h3>
            <p>{{ t('adminSettings.brandDesc') }}</p>
          </div>
        </header>
        <el-form label-position="top" class="setting-form">
          <el-form-item :label="t('adminSettings.platformName')">
            <el-input v-model="form.platformName" maxlength="20" show-word-limit :placeholder="t('adminSettings.platformNamePlaceholder')" />
          </el-form-item>
          <el-form-item :label="t('adminSettings.slogan')">
            <el-input v-model="form.slogan" maxlength="24" show-word-limit :placeholder="t('adminSettings.sloganPlaceholder')" />
          </el-form-item>
          <p class="brand-hint">{{ t('adminSettings.brandHint') }}</p>
          <div class="form-row">
            <el-form-item :label="t('adminSettings.servicePhone')">
              <el-input v-model="form.servicePhone" />
            </el-form-item>
            <el-form-item :label="t('adminSettings.serviceTime')">
              <el-input v-model="form.serviceTime" />
            </el-form-item>
          </div>
          <el-form-item :label="t('adminSettings.serviceEmail')">
            <el-input v-model="form.serviceEmail" />
          </el-form-item>
        </el-form>
      </section>

      <section class="setting-card">
        <header class="setting-head">
          <span class="setting-icon green"><el-icon><Connection /></el-icon></span>
          <div>
            <h3>{{ t('adminSettings.matchTitle') }}</h3>
            <p>{{ t('adminSettings.matchDesc') }}</p>
          </div>
          <el-tag :type="weightValid ? 'success' : 'danger'" size="small" effect="light" class="weight-tag">
            {{ t('adminSettings.weightTotal', { n: weightTotal }) }}
          </el-tag>
        </header>

        <div class="slider-block">
          <div class="slider-row">
            <label>{{ t('adminSettings.wDistance') }}</label>
            <el-slider v-model="form.weightDistance" :min="0" :max="100" :step="5" show-stops />
            <span>{{ form.weightDistance }}%</span>
          </div>
          <div class="slider-row">
            <label>{{ t('adminSettings.wSkill') }}</label>
            <el-slider v-model="form.weightSkill" :min="0" :max="100" :step="5" show-stops />
            <span>{{ form.weightSkill }}%</span>
          </div>
          <div class="slider-row">
            <label>{{ t('adminSettings.wRating') }}</label>
            <el-slider v-model="form.weightRating" :min="0" :max="100" :step="5" show-stops />
            <span>{{ form.weightRating }}%</span>
          </div>
          <div class="slider-row">
            <label>{{ t('adminSettings.wCompleted') }}</label>
            <el-slider v-model="form.weightCompleted" :min="0" :max="100" :step="5" show-stops />
            <span>{{ form.weightCompleted }}%</span>
          </div>
          <div class="slider-row">
            <label>{{ t('adminSettings.wIdle') }}</label>
            <el-slider v-model="form.weightIdle" :min="0" :max="100" :step="5" show-stops />
            <span>{{ form.weightIdle }}%</span>
          </div>
        </div>

        <div class="threshold-block">
          <div class="threshold-head">
            <span>{{ t('adminSettings.threshold') }}</span>
            <strong>{{ t('adminSettings.thresholdScore', { n: form.matchThreshold }) }}</strong>
          </div>
          <el-slider v-model="form.matchThreshold" :min="50" :max="95" :step="1" />
          <p class="threshold-tip">{{ t('adminSettings.thresholdTip') }}</p>
        </div>

        <div class="switch-list">
          <div class="switch-row">
            <div><strong>{{ t('adminSettings.autoMatch') }}</strong><span>{{ t('adminSettings.autoMatchDesc') }}</span></div>
            <el-switch v-model="form.autoMatch" :aria-label="t('adminSettings.autoMatch')" />
          </div>
          <div class="switch-row">
            <div><strong>{{ t('adminSettings.urgentFirst') }}</strong><span>{{ t('adminSettings.urgentFirstDesc') }}</span></div>
            <el-switch v-model="form.urgentFirst" :aria-label="t('adminSettings.urgentFirst')" />
          </div>
        </div>
      </section>

      <section class="setting-card">
        <header class="setting-head">
          <span class="setting-icon orange"><el-icon><Bell /></el-icon></span>
          <div>
            <h3>{{ t('adminSettings.notifyTitle') }}</h3>
            <p>{{ t('adminSettings.notifyDesc') }}</p>
          </div>
        </header>
        <div class="switch-list">
          <div class="switch-row">
            <div><strong>{{ t('adminSettings.pushSwitch') }}</strong><span>{{ t('adminSettings.pushSwitchDesc') }}</span></div>
            <el-switch v-model="form.messagePush" :aria-label="t('adminSettings.pushSwitch')" />
          </div>
          <div class="switch-row">
            <div><strong>{{ t('adminSettings.dailyReport') }}</strong><span>{{ t('adminSettings.dailyReportDesc') }}</span></div>
            <el-switch v-model="form.dailyReport" :aria-label="t('adminSettings.dailyReport')" />
          </div>
          <div class="switch-row">
            <div><strong>{{ t('adminSettings.reviewAudit') }}</strong><span>{{ t('adminSettings.reviewAuditDesc') }}</span></div>
            <el-switch v-model="form.reviewAudit" :aria-label="t('adminSettings.reviewAudit')" />
          </div>
        </div>
      </section>

      <section class="setting-card">
        <header class="setting-head">
          <span class="setting-icon purple"><el-icon><Lock /></el-icon></span>
          <div>
            <h3>{{ t('adminSettings.securityTitle') }}</h3>
            <p>{{ t('adminSettings.securityDesc') }}</p>
          </div>
        </header>
        <ul class="notice-list">
          <li>{{ t('adminSettings.notice1') }}</li>
          <li>{{ t('adminSettings.notice2') }}</li>
          <li>{{ t('adminSettings.notice3') }}</li>
          <li>{{ t('adminSettings.notice4') }}</li>
        </ul>
        <el-button class="security-btn" plain @click="openPwd">
          <el-icon><Key /></el-icon> {{ t('adminSettings.changePassword') }}
        </el-button>
        <p v-if="updatedAt" class="updated-at">{{ t('adminSettings.updatedAt', { time: updatedAt }) }}</p>
      </section>
    </div>

    <el-dialog v-model="pwdVisible" :title="t('adminSettings.pwdTitle')" width="420px" append-to-body>
      <el-form label-position="top">
        <el-form-item :label="t('adminSettings.oldPassword')">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password :placeholder="t('adminSettings.oldPasswordPlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('adminSettings.newPassword')">
          <el-input v-model="pwdForm.newPassword" type="password" show-password :placeholder="t('adminSettings.newPasswordPlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('adminSettings.confirmPassword')">
          <el-input v-model="pwdForm.confirm" type="password" show-password :placeholder="t('adminSettings.confirmPasswordPlaceholder')" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">{{ t('adminSettings.cancel') }}</el-button>
        <el-button type="primary" :loading="pwdSaving" @click="submitPassword">{{ t('adminSettings.confirmChange') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.brand-hint { margin: -6px 0 12px; color: var(--color-text-muted); font-size: 10px; line-height: 1.7; }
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
