/**
 * 接取提醒：Web Audio 提示音 + navigator.vibrate 震动。
 * 浏览器限制说明：
 * - 自动播放策略要求先有用户手势（点击“发布悬赏”或“测试提醒”）才能创建 / 恢复 AudioContext；
 * - iOS Safari 在静音 / 低电量模式可能不播放声音，后台标签页或锁屏时振动与音频都会被暂停。
 */

let audioCtx: AudioContext | null = null
let activeOscillators: OscillatorNode[] = []
let loopTimer: number | null = null
let looping = false

function getAudioContext(): AudioContext | null {
  if (typeof window === 'undefined') return null
  try {
    if (!audioCtx) {
      const Ctor =
        window.AudioContext ||
        (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext
      if (!Ctor) return null
      audioCtx = new Ctor()
    }
    return audioCtx
  } catch {
    return null
  }
}

/** 必须在用户点击等手势回调里调用一次，解锁后续自动播放 */
export function unlockAudio(): boolean {
  const ctx = getAudioContext()
  if (!ctx) return false
  try {
    if (ctx.state === 'suspended') void ctx.resume()
    return true
  } catch {
    return false
  }
}

function scheduleBeep(ctx: AudioContext, frequency: number, startAt: number, duration: number, volume = 0.22) {
  const osc = ctx.createOscillator()
  const gain = ctx.createGain()
  osc.type = 'sine'
  osc.frequency.setValueAtTime(frequency, startAt)
  gain.gain.setValueAtTime(0.0001, startAt)
  // 快速淡入淡出，避免爆音
  gain.gain.exponentialRampToValueAtTime(volume, startAt + 0.02)
  gain.gain.setValueAtTime(volume, startAt + Math.max(0.04, duration - 0.05))
  gain.gain.exponentialRampToValueAtTime(0.0001, startAt + duration)
  osc.connect(gain)
  gain.connect(ctx.destination)
  osc.start(startAt)
  osc.stop(startAt + duration + 0.02)
  activeOscillators.push(osc)
  osc.onended = () => {
    try {
      osc.disconnect()
      gain.disconnect()
    } catch {
      // 忽略已断开的节点
    }
    activeOscillators = activeOscillators.filter((item) => item !== osc)
  }
}

/** 播放一次“叮咚叮咚”提示音型（约 1.6 秒） */
export function playAlertPattern() {
  const ctx = getAudioContext()
  if (!ctx) return
  try {
    if (ctx.state === 'suspended') void ctx.resume()
    const now = ctx.currentTime + 0.03
    scheduleBeep(ctx, 880, now, 0.18, 0.24)
    scheduleBeep(ctx, 1174.66, now + 0.24, 0.2, 0.24)
    scheduleBeep(ctx, 880, now + 0.52, 0.18, 0.24)
    scheduleBeep(ctx, 1567.98, now + 0.76, 0.34, 0.26)
  } catch {
    // 音频设备不可用时静默降级，页面仍有文字与 aria-live 播报
  }
}

/** 震动一次：长-短-长-短-长 */
export function vibrateOnce() {
  try {
    if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
      navigator.vibrate([320, 140, 320, 140, 520])
    }
  } catch {
    // 某些浏览器会因权限或策略拒绝震动，忽略即可
  }
}

export function stopVibration() {
  try {
    if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
      navigator.vibrate(0)
    }
  } catch {
    // 忽略
  }
}

/** 单次测试提醒：解锁音频 + 响一次 + 震动一次 */
export function playTestAlert() {
  unlockAudio()
  playAlertPattern()
  vibrateOnce()
}

/** 开始循环提醒（被接取时调用），直到调用 stopAlert 或关闭开关 */
export function startAlertLoop() {
  if (looping) return
  looping = true
  playAlertPattern()
  vibrateOnce()
  loopTimer = window.setInterval(() => {
    playAlertPattern()
    vibrateOnce()
  }, 2600)
}

/** 停止提醒：清除循环、停止正在发声的振荡器、取消震动 */
export function stopAlert() {
  looping = false
  if (loopTimer !== null) {
    window.clearInterval(loopTimer)
    loopTimer = null
  }
  for (const osc of activeOscillators) {
    try {
      osc.stop()
      osc.disconnect()
    } catch {
      // 已结束的振荡器忽略
    }
  }
  activeOscillators = []
  stopVibration()
}

/** 当前环境是否至少支持声音或震动之一 */
export function canAlert(): boolean {
  if (typeof window === 'undefined') return false
  const hasAudio =
    typeof window.AudioContext !== 'undefined' ||
    typeof (window as unknown as { webkitAudioContext?: unknown }).webkitAudioContext !== 'undefined'
  const hasVibrate = typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function'
  return hasAudio || hasVibrate
}