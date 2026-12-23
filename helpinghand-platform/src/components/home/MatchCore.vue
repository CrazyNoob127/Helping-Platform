<script setup lang="ts">
import { computed, onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Aim, Check, ArrowRight } from '@element-plus/icons-vue'

const router = useRouter()

defineProps<{ inline?: boolean }>()

type Phase = 'idle' | 'matching' | 'done'

const phase = ref<Phase>('idle')
const seconds = ref(0)
const found = ref(0)
const stopped = ref(false)
const reducedMotion = ref(false)

if (typeof window !== 'undefined' && window.matchMedia) {
  reducedMotion.value = window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

interface Slip {
  id: number
  label: string
  dist: string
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

const POOL: Array<{ label: string; dist: string; urgent?: boolean }> = [
  { label: '代取快递', dist: '120m' },
  { label: '修水龙头', dist: '80m', urgent: true },
  { label: '代遛狗', dist: '260m' },
  { label: '代取药', dist: '150m' },
  { label: '帮忙搬家', dist: '340m' },
  { label: '取文件', dist: '210m' },
  { label: '代买早餐', dist: '95m' },
  { label: '电脑维修', dist: '180m' },
  { label: '陪诊取药', dist: '300m' }
]

function spawnSlip() {
  if (reducedMotion.value) return
  const item = POOL[Math.floor(Math.random() * POOL.length)]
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

  if (!reducedMotion.value) {
    for (let i = 0; i < 6; i += 1) spawnSlip()
    spawner = window.setInterval(spawnSlip, 620)
  }

  timer = window.setInterval(() => {
    seconds.value += 1
    found.value = Math.min(12, 6 + Math.floor(seconds.value * 1.6))
    if (seconds.value >= 5) finish()
  }, 1000)
}

function stop() {
  clearTimers()
  stopped.value = true
  phase.value = 'done'
  found.value = Math.max(found.value, 6)
  slips.value = []
}

function finish() {
  clearTimers()
  stopped.value = false
  phase.value = 'done'
  found.value = 12
  slips.value = []
}

function restart() {
  clearTimers()
  phase.value = 'idle'
  seconds.value = 0
  found.value = 0
  stopped.value = false
  slips.value = []
}

function viewResults() {
  router.push('/matching')
}

onBeforeUnmount(clearTimers)

const timeText = computed(() => `00:${String(seconds.value).padStart(2, '0')}`)

const hintText = computed(() => {
  if (phase.value === 'matching') return `已发现附近 ${found.value} 位可响应邻居…`
  if (phase.value === 'done') {
    return stopped.value ? `已停止 · 已发现 ${found.value} 位附近邻居` : '匹配完成 · 80m 内有邻居可响应'
  }
  return '根据任务地点匹配最近邻居'
})
</script>

<template>
  <section class="match-core" :class="{ inline }" aria-label="一键智能匹配">
    <!-- 背景雷达装饰 -->
    <div class="radar-deco" aria-hidden="true">
      <span class="ring ring-1"></span>
      <span class="ring ring-2"></span>
      <span class="ring ring-3"></span>
      <span class="corner-tag tag-1">80m</span>
      <span class="corner-tag tag-2">120m</span>
      <span class="corner-tag tag-3">260m</span>
      <span class="corner-tag tag-4">1km</span>
    </div>

    <!-- 汇聚任务纸条层 -->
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
        <em v-if="slip.urgent">紧急</em>
      </span>
    </div>

    <div class="match-center">
      <button
        type="button"
        class="match-btn"
        :class="{ matching: phase === 'matching', done: phase === 'done' }"
        :aria-pressed="phase === 'matching'"
        :aria-label="phase === 'matching' ? '停止匹配' : '一键智能匹配'"
        @click="phase === 'matching' ? stop() : start()"
      >
        <span class="btn-ring"></span>
        <span class="btn-inner">
          <template v-if="phase === 'matching'">
            <span class="timer">{{ timeText }}</span>
            <span class="btn-label">匹配中</span>
          </template>
          <template v-else-if="phase === 'done'">
            <el-icon class="btn-icon"><Check /></el-icon>
            <span class="btn-label">匹配完成</span>
          </template>
          <template v-else>
            <el-icon class="btn-icon"><Aim /></el-icon>
            <span class="btn-label">一键智能匹配</span>
          </template>
        </span>
      </button>

      <p class="match-hint" :class="phase" role="status" aria-live="polite">{{ hintText }}</p>

      <div class="match-actions">
        <button v-if="phase === 'matching'" type="button" class="stop-btn" @click="stop">
          停止匹配
        </button>
        <template v-else-if="phase === 'done'">
          <button type="button" class="result-btn btn-sticker btn-sticker--sm" @click="viewResults">
            查看匹配结果
            <el-icon><ArrowRight /></el-icon>
          </button>
          <button type="button" class="again-btn" @click="restart">再匹配一次</button>
        </template>
      </div>
    </div>
  </section>
</template>

<style scoped lang="scss">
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
  border: 1.5px dashed rgba(184, 74, 57, 0.26);
}
.ring-1 { width: 248px; height: 248px; }
.ring-2 { width: 372px; height: 372px; }
.ring-3 { width: 496px; height: 496px; border-color: rgba(111, 125, 78, 0.22); }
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
.tag-2 { top: 26px; right: 32px; color: #55633a; }
.tag-3 { bottom: 20px; left: 36px; color: #55633a; }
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
  background: #d45832;
  box-shadow: 0 0 0 3px rgba(212, 88, 50, 0.18);
  flex: none;
}
.task-slip em {
  font-style: normal;
  font-size: 9px;
  font-weight: 800;
  color: #fff8ec;
  background: #b84a39;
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
  background: radial-gradient(circle at 32% 28%, #e8794a, #d45832 58%, #b8432a);
  box-shadow: 6px 6px 0 #2a1b12, 0 14px 30px rgba(184, 67, 42, 0.35);
  cursor: pointer;
  display: grid;
  place-items: center;
  transition: transform 0.18s cubic-bezier(0.22, 1, 0.36, 1), box-shadow 0.18s;
}
.match-btn:hover {
  transform: rotate(0deg) translateY(-2px) scale(1.02);
  box-shadow: 8px 8px 0 #2a1b12, 0 16px 34px rgba(184, 67, 42, 0.4);
}
.match-btn:active {
  transform: translateY(2px) scale(0.98);
  box-shadow: 3px 3px 0 #2a1b12;
}
.match-btn:focus-visible { outline: 3px solid #e8a838; outline-offset: 4px; }
.btn-inner {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  color: #fff8ec;
}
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
  border: 2px dashed rgba(212, 88, 50, 0.55);
  animation: spin 9s linear infinite;
  pointer-events: none;
}
.match-btn.matching .btn-ring {
  inset: -16px;
  border-color: rgba(184, 74, 57, 0.7);
  animation-duration: 3.2s;
}
.match-btn.matching { animation: btnPulse 1.6s ease-in-out infinite; }
.match-btn.matching::after {
  content: "";
  position: absolute;
  inset: -26px;
  border-radius: 50%;
  border: 2px solid rgba(212, 88, 50, 0.35);
  animation: expand 1.8s ease-out infinite;
  pointer-events: none;
}
@keyframes spin { to { transform: rotate(360deg); } }
@keyframes btnPulse {
  0%, 100% { box-shadow: 6px 6px 0 #2a1b12, 0 0 0 0 rgba(212, 88, 50, 0.45); }
  50% { box-shadow: 6px 6px 0 #2a1b12, 0 0 0 18px rgba(212, 88, 50, 0); }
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
.match-hint.done { color: #55633a; font-weight: 800; }

.match-actions {
  min-height: 34px;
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
  color: #6b4f3a;
  font-size: 12px;
  text-decoration: underline;
  cursor: pointer;
}

@media (max-width: 640px) {
  .match-core { padding: 26px 10px; }
  .match-btn { width: 140px; height: 140px; }
  .btn-label { font-size: 15px; }
  .ring-3, .corner-tag { display: none; }
  .task-slip { width: 132px; margin-left: -66px; }
}

@media (prefers-reduced-motion: reduce) {
  .btn-ring,
  .match-btn.matching,
  .match-btn.matching::after { animation: none; }
  .task-slip { display: none; }
}
</style>
