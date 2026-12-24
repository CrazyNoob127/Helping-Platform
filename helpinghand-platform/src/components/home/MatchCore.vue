<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { tList } from '@/i18n'
import { Aim, Check, ArrowRight } from '@element-plus/icons-vue'

const router = useRouter()
const { t } = useI18n()

defineProps<{ inline?: boolean }>()

type Phase = 'idle' | 'matching' | 'done'

const phase = ref<Phase>('idle')
const seconds = ref(0)
const found = ref(0)
const stopped = ref(false)
const reducedMotion = ref(false)

let motionQuery: MediaQueryList | undefined

function syncMotionPreference() {
  reducedMotion.value = motionQuery?.matches ?? false
  // 匹配过程中用户开启“减少动态效果”：立即停掉纸条飘动
  if (reducedMotion.value) slips.value = []
}

onMounted(() => {
  if (typeof window !== 'undefined' && window.matchMedia) {
    motionQuery = window.matchMedia('(prefers-reduced-motion: reduce)')
    reducedMotion.value = motionQuery.matches
    motionQuery.addEventListener('change', syncMotionPreference)
  }
})

onBeforeUnmount(() => {
  motionQuery?.removeEventListener('change', syncMotionPreference)
  clearTimers()
})

interface Slip {
  id: number
  label: string
  dist: string
  lang?: string
  urgent?: boolean
  sx: number
  sy: number
  dur: number
  delay: number
  rot: number
  scale: number
}

const slips = ref<Slip[]>([])
let timer: number | undefined
let spawner: number | undefined
let uid = 0
let midpointAnnounced = false

interface PoolItem {
  label: string
  dist: string
  /** 沟通语言短标签：仅用于纸条装饰展示，已控制长度 */
  lang: string
  urgent?: boolean
}

/** 纸条文案随语言切换；英文刻意用短词，避免动画中溢出纸条 */
const pool = computed(() => tList<PoolItem>('matchCore.pool'))

/** 飘动纸条的等价文本信息（供读屏与不支持动画的场景读取） */
const slipSamples = computed(() => pool.value.slice(0, 4))
/** 雷达节点 / 距离圈的等价文本信息 */
const radarNodes = computed(() => tList<string>('matchCore.radarNodes'))

/* ---------------- 无障碍播报：只存 key + 参数，语言切换后自动重新翻译 ---------------- */
const announceState = reactive<{ key: string; params: Record<string, unknown> }>({ key: '', params: {} })
const announcement = computed(() => (announceState.key ? t(announceState.key, announceState.params) : ''))

async function say(key: string, params: Record<string, unknown> = {}) {
  announceState.key = ''
  announceState.params = {}
  await nextTick()
  announceState.key = key
  announceState.params = params
}

function spawnSlip() {
  if (reducedMotion.value) return
  const list = pool.value
  const item = list[Math.floor(Math.random() * list.length)]
  const angle = Math.random() * Math.PI * 2
  const radius = Math.min(232, window.innerWidth * 0.3)
  slips.value.push({
    id: ++uid,
    ...item,
    sx: Math.cos(angle) * radius,
    sy: Math.sin(angle) * radius * 0.58,
    dur: 2.4 + Math.random() * 1.4,
    delay: Math.random() * 0.35,
    rot: Math.random() * 24 - 12,
    scale: 0.85 + Math.random() * 0.3
  })
  if (slips.value.length > 12) slips.value.shift()
}

function onSlipEnd(event: AnimationEvent) {
  const id = (event.target as HTMLElement).dataset.id
  if (id) slips.value = slips.value.filter((slip) => String(slip.id) !== id)
}

function clearTimers() {
  if (timer) {
    window.clearInterval(timer)
    timer = undefined
  }
  if (spawner) {
    window.clearInterval(spawner)
    spawner = undefined
  }
}

function start() {
  if (phase.value === 'matching') return
  phase.value = 'matching'
  stopped.value = false
  seconds.value = 0
  found.value = 6
  slips.value = []
  midpointAnnounced = false
  say('matchCore.announceStart')

  if (!reducedMotion.value) {
    for (let i = 0; i < 6; i += 1) spawnSlip()
    spawner = window.setInterval(spawnSlip, 620)
  }

  timer = window.setInterval(() => {
    seconds.value += 1
    found.value = Math.min(12, 6 + Math.floor(seconds.value * 1.6))
    if (seconds.value === 3 && !midpointAnnounced) {
      midpointAnnounced = true
      say('matchCore.announceMidpoint', { n: found.value })
    }
    if (seconds.value >= 5) finish()
  }, 1000)
}

function stop() {
  clearTimers()
  stopped.value = true
  phase.value = 'done'
  found.value = Math.max(found.value, 6)
  slips.value = []
  say('matchCore.announceStop', { n: found.value })
}

function finish() {
  clearTimers()
  stopped.value = false
  phase.value = 'done'
  found.value = 12
  slips.value = []
  say('matchCore.announceFinish')
}

function restart() {
  clearTimers()
  phase.value = 'idle'
  seconds.value = 0
  found.value = 0
  stopped.value = false
  slips.value = []
  say('matchCore.announceReset')
}

function viewResults() {
  router.push('/matching')
}

const timeText = computed(() => `00:${String(seconds.value).padStart(2, '0')}`)

const hintText = computed(() => {
  if (phase.value === 'matching') return t('matchCore.hintMatching', { n: found.value })
  if (phase.value === 'done') {
    return stopped.value ? t('matchCore.hintStopped', { n: found.value }) : t('matchCore.hintDone')
  }
  return t('matchCore.hintIdle')
})

/** 按钮的可访问名称：随阶段变化但保持稳定，避免读屏被计时逐秒触发 */
const matchButtonLabel = computed(() => {
  if (phase.value === 'matching') return t('matchCore.btnStopAria')
  if (phase.value === 'done') {
    return stopped.value ? t('matchCore.btnRestartAriaStopped') : t('matchCore.btnRestartAriaDone')
  }
  return t('matchCore.btnStartAria')
})
</script>

<template>
  <section class="match-core" :class="{ inline }" aria-labelledby="match-core-title">
    <h2 id="match-core-title" class="sr-only">{{ t('matchCore.title') }}</h2>

    <!-- 背景雷达装饰（纯装饰，读屏使用下方等价列表） -->
    <div class="radar-deco" aria-hidden="true">
      <span class="ring ring-1"></span>
      <span class="ring ring-2"></span>
      <span class="ring ring-3"></span>
      <span class="corner-tag tag-1">80m</span>
      <span class="corner-tag tag-2">120m</span>
      <span class="corner-tag tag-3">260m</span>
      <span class="corner-tag tag-4">1km</span>
    </div>

    <!-- 汇聚任务纸条层（纯装饰动效，等价信息见下方 sr-only 列表） -->
    <div class="slip-layer" aria-hidden="true">
      <span
        v-for="slip in slips"
        :key="slip.id"
        class="task-slip"
        :data-id="slip.id"
        :style="{
          '--sx': `${slip.sx}px`,
          '--sy': `${slip.sy}px`,
          '--dur': `${slip.dur}s`,
          '--delay': `${slip.delay}s`,
          '--rot': `${slip.rot}deg`,
          '--scale': slip.scale
        }"
        @animationend="onSlipEnd"
      >
        <i class="slip-dot"></i>
        {{ slip.label }} · {{ slip.dist }}
        <em v-if="slip.urgent">{{ t('matchCore.urgentTag') }}</em>
        <i v-if="slip.lang" class="slip-lang">{{ slip.lang }}</i>
      </span>
    </div>

    <!-- 雷达与纸条的文本等价信息 -->
    <div class="sr-only">
      <p>
        {{ t('matchCore.radarInfoPrefix') }}<span v-for="(node, index) in radarNodes" :key="node">{{ node }}<template v-if="index < radarNodes.length - 1">{{ t('common.listSep') }}</template></span>
      </p>
      <p>{{ t('matchCore.slipExplain') }}</p>
      <ul>
        <li v-for="item in slipSamples" :key="item.label">
          {{ t('matchCore.slipItem', { label: item.label, dist: item.dist, lang: item.lang }) }}{{ item.urgent ? t('matchCore.slipUrgent') : '' }}
        </li>
      </ul>
    </div>

    <div class="match-center">
      <button
        type="button"
        class="match-btn"
        :class="{ matching: phase === 'matching', done: phase === 'done' }"
        :aria-label="matchButtonLabel"
        @click="phase === 'matching' ? stop() : start()"
      >
        <span class="btn-ring" aria-hidden="true"></span>
        <span class="btn-inner">
          <template v-if="phase === 'matching'">
            <span class="timer" aria-hidden="true">{{ timeText }}</span>
            <span class="btn-label">{{ t('matchCore.labelMatching') }}</span>
          </template>
          <template v-else-if="phase === 'done'">
            <span class="btn-icon-wrap" aria-hidden="true"><el-icon class="btn-icon"><Check /></el-icon></span>
            <span class="btn-label">{{ t('matchCore.labelDone') }}</span>
          </template>
          <template v-else>
            <span class="btn-icon-wrap" aria-hidden="true"><el-icon class="btn-icon"><Aim /></el-icon></span>
            <span class="btn-label">{{ t('matchCore.labelIdle') }}</span>
          </template>
        </span>
      </button>

      <!-- 视觉提示随秒刷新，但不做 live 播报；播报由下方独立的 status 区域承担 -->
      <p class="match-hint" :class="phase">{{ hintText }}</p>
      <p class="sr-only" role="status" aria-live="polite">{{ announcement }}</p>

      <div class="match-actions">
        <button v-if="phase === 'matching'" type="button" class="stop-btn" @click="stop">
          {{ t('matchCore.stop') }}
        </button>
        <template v-else-if="phase === 'done'">
          <button type="button" class="result-btn btn-sticker btn-sticker--sm" @click="viewResults">
            {{ t('matchCore.viewResults') }}
            <el-icon aria-hidden="true"><ArrowRight /></el-icon>
          </button>
          <button type="button" class="again-btn" @click="restart">{{ t('matchCore.again') }}</button>
        </template>
      </div>
    </div>
  </section>
</template>

<style scoped lang="scss">
/* 英文纸条更长：略微压缩字距，保证纸条宽度内不折行 */
html[lang='en-US'] .task-slip {
  letter-spacing: 0;
  font-size: 11px;
}

html[lang='en-US'] .match-hint {
  letter-spacing: 0;
}

.match-core {
  position: relative;
  overflow: hidden;
  display: grid;
  place-items: center;
  padding: 36px 16px 32px;
  border: 1.5px dashed #d8c39e;
  border-radius: 22px;
  background:
    radial-gradient(520px 240px at 50% 0%, rgba(232, 168, 56, 0.14), transparent 62%),
    linear-gradient(170deg, rgba(255, 253, 247, 0.72), rgba(251, 243, 226, 0.55));
}

/* 内联模式：嵌入首页英雄区，去掉自身卡片边框与底色 */
.match-core.inline {
  width: 100%;
  min-height: 330px;
  padding: 0;
  border: 0;
  border-radius: 0;
  background: transparent;
}
.match-core.inline .corner-tag { display: none; }
.match-core.inline .ring-1 { width: 216px; height: 216px; }
.match-core.inline .ring-2 { width: 316px; height: 316px; }
.match-core.inline .ring-3 { width: 416px; height: 416px; }

/* 雷达底环 */
.radar-deco {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  pointer-events: none;
}
.ring {
  position: absolute;
  border-radius: 50%;
  border: 1.5px dashed rgba(168, 60, 44, 0.34);
}
.ring-1 { width: 248px; height: 248px; }
.ring-2 { width: 372px; height: 372px; }
.ring-3 { width: 496px; height: 496px; border-color: rgba(95, 108, 64, 0.32); }
.corner-tag {
  position: absolute;
  font-family: var(--font-data);
  font-size: 10px;
  font-weight: 800;
  color: #b8432a;
  background: #fffdf7;
  border: 1.5px solid #2a1b12;
  border-radius: 6px;
  padding: 1px 7px;
  box-shadow: 1.5px 1.5px 0 rgba(42, 27, 18, 0.8);
}
.tag-1 { top: 18px; left: 26px; }
.tag-2 { top: 26px; right: 32px; color: #52603a; }
.tag-3 { bottom: 20px; left: 36px; color: #52603a; }
.tag-4 { bottom: 26px; right: 28px; }

/* 汇聚纸条 */
.slip-layer {
  position: absolute;
  inset: 0;
  pointer-events: none;
}
.task-slip {
  position: absolute;
  left: 50%;
  top: 50%;
  width: 150px;
  margin-left: -75px;
  margin-top: -22px;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 9px;
  background: #fffdf7;
  border: 1.5px solid #d8c39e;
  border-radius: 8px;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.14);
  font-family: var(--font-note);
  font-size: 12px;
  color: #3b2416;
  white-space: nowrap;
  transform: translate(var(--sx), var(--sy)) rotate(var(--rot)) scale(var(--scale));
  opacity: 0;
  animation: converge var(--dur) cubic-bezier(0.45, 0, 0.7, 0.4) var(--delay) both;
  will-change: transform, opacity;
}
.slip-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #c0492a;
  box-shadow: 0 0 0 3px rgba(192, 73, 42, 0.18);
  flex: none;
}
/* 纸条语言标签：贴角小票根，限宽省略，避免飘动动画中撑破纸条 */
.slip-lang {
  position: absolute;
  top: -10px;
  right: -6px;
  max-width: 66px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  padding: 0 5px;
  border: 1.2px solid #6b4a18;
  border-radius: 4px 6px 5px 7px / 6px 4px 7px 5px;
  color: #6f4a12;
  background: #f6e3ad;
  box-shadow: 1px 1px 0 rgba(42, 27, 18, 0.16);
  font-style: normal;
  font-size: 9px;
  font-weight: 800;
  line-height: 1.6;
}
.task-slip em {
  font-style: normal;
  font-size: 10px;
  font-weight: 800;
  color: #fff8ec;
  background: #a83c2c;
  border-radius: 4px;
  padding: 0 5px;
  margin-left: auto;
}
@keyframes converge {
  0% { transform: translate(var(--sx), var(--sy)) rotate(var(--rot)) scale(var(--scale)); opacity: 0; }
  12% { opacity: 1; }
  58% { opacity: 1; }
  80% { opacity: 0; }
  100% { transform: translate(0, 0) rotate(0deg) scale(0.22); opacity: 0; }
}

/* 中央按钮 */
.match-center {
  position: relative;
  z-index: 2;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
}
.match-btn {
  position: relative;
  width: 168px;
  height: 168px;
  border-radius: 50%;
  border: 3px solid #2a1b12;
  background: radial-gradient(circle at 32% 28%, #d4653c, #c0492a 58%, #a8441f);
  box-shadow: 6px 6px 0 #2a1b12, 0 14px 30px rgba(168, 67, 42, 0.35);
  cursor: pointer;
  display: grid;
  place-items: center;
  transition: transform 0.18s cubic-bezier(0.22, 1, 0.36, 1), box-shadow 0.18s;
}
.match-btn:hover {
  transform: rotate(0deg) translateY(-2px) scale(1.02);
  box-shadow: 8px 8px 0 #2a1b12, 0 16px 34px rgba(168, 67, 42, 0.4);
}
.match-btn:active {
  transform: translateY(2px) scale(0.98);
  box-shadow: 3px 3px 0 #2a1b12;
}
/* 焦点环：深色底用亮黄外环 + 深墨内描边，任何背景下都可见 */
.match-btn:focus-visible {
  outline: 3px solid #ffd76a;
  outline-offset: 5px;
  box-shadow: 0 0 0 3px #2a1b12, 6px 6px 0 #2a1b12;
}
.btn-inner {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  color: #fff8ec;
}
.btn-icon-wrap { display: inline-flex; }
.btn-icon { font-size: 30px; }
.btn-label {
  font-family: var(--font-slogan);
  font-weight: 900;
  font-size: 17px;
  letter-spacing: 1px;
  text-shadow: 0 1px 0 rgba(42, 27, 18, 0.35);
}
.timer {
  font-family: var(--font-data);
  font-size: 34px;
  font-weight: 800;
  line-height: 1;
  letter-spacing: 1px;
}
.btn-ring {
  position: absolute;
  inset: -10px;
  border-radius: 50%;
  border: 2px dashed rgba(168, 60, 44, 0.55);
  animation: spin 9s linear infinite;
  pointer-events: none;
}
.match-btn.matching .btn-ring {
  inset: -16px;
  border-color: rgba(168, 60, 44, 0.7);
  animation-duration: 3.2s;
}
.match-btn.matching { animation: btnPulse 1.6s ease-in-out infinite; }
.match-btn.matching::after {
  content: "";
  position: absolute;
  inset: -26px;
  border-radius: 50%;
  border: 2px solid rgba(168, 60, 44, 0.35);
  animation: expand 1.8s ease-out infinite;
  pointer-events: none;
}
@keyframes spin { to { transform: rotate(360deg); } }
@keyframes btnPulse {
  0%, 100% { box-shadow: 6px 6px 0 #2a1b12, 0 0 0 0 rgba(168, 60, 44, 0.45); }
  50% { box-shadow: 6px 6px 0 #2a1b12, 0 0 0 18px rgba(168, 60, 44, 0); }
}
@keyframes expand {
  0% { transform: scale(0.85); opacity: 0.8; }
  100% { transform: scale(1.25); opacity: 0; }
}

.match-hint {
  margin: 0;
  min-height: 20px;
  font-family: var(--font-note);
  font-size: 14px;
  color: #6b4f3a;
  text-align: center;
}
.match-hint.matching { color: #b8432a; font-weight: 700; }
.match-hint.done { color: #4b5730; font-weight: 800; }

.match-actions {
  min-height: 44px;
  display: flex;
  align-items: center;
  gap: 12px;
}
.stop-btn {
  border: 1.5px solid #2a1b12;
  background: #fffdf7;
  color: #b8432a;
  font-weight: 800;
  font-size: 12px;
  min-height: var(--tap-min);
  padding: 6px 16px;
  border-radius: 9px;
  box-shadow: 2px 2px 0 #2a1b12;
  cursor: pointer;
  transition: transform 0.15s, box-shadow 0.15s;
}
.stop-btn:hover { transform: translateY(-1px); box-shadow: 3px 3px 0 #2a1b12; }
.again-btn {
  border: 0;
  background: transparent;
  color: #5b3d1c;
  font-size: 12px;
  min-height: var(--tap-min);
  padding: 0 6px;
  text-decoration: underline;
  cursor: pointer;
}

@media (max-width: 768px) {
  /* 内联雷达环按视口收窄，320px 下也不会撑出横向滚动 */
  .match-core.inline { min-height: 240px; padding: 10px 0 6px; }
  .match-core.inline .ring-1 { width: 176px; height: 176px; }
  .match-core.inline .ring-2 { width: 250px; height: 250px; }
  .match-core.inline .ring-3 { display: none; }
  .match-hint { font-size: 13px; padding: 0 8px; }
}

@media (max-width: 640px) {
  .match-core { padding: 26px 10px; }
  .match-btn { width: 140px; height: 140px; }
  .btn-label { font-size: 15px; }
  .ring-3, .corner-tag { display: none; }
  .task-slip { width: 132px; margin-left: -66px; }
}

@media (max-width: 360px) {
  .match-btn { width: 132px; height: 132px; }
  .btn-icon { font-size: 26px; }
  .btn-label { font-size: 14px; }
  .match-actions { flex-wrap: wrap; justify-content: center; }
}

/* 尊重减少动态效果：关闭旋转/脉冲/飘动，仅保留静态展示 */
@media (prefers-reduced-motion: reduce) {
  .btn-ring,
  .match-btn.matching,
  .match-btn.matching::after { animation: none; }
  .task-slip { display: none; }
  .match-btn { transition: none; }
}
</style>
