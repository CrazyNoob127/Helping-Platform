/**
 * 音频上传校验：与后端（Java AsrService / ai_service）保持一致：
 * - 仅 WAV / MP3 / FLAC / OGG；
 * - ≤ 10 MB；
 * - ≤ 30 秒（浏览器可读元数据时提前拦截，读不到则交给后端按真实时长判断）。
 *
 * 错误 key 统一使用 ai.lid.*（前端 i18n/modules/lid.ts 与 Java messages 同名同义）。
 */
export const AUDIO_UPLOAD_MAX_BYTES = 10 * 1024 * 1024
export const AUDIO_UPLOAD_MAX_SECONDS = 30
export const AUDIO_UPLOAD_ACCEPT = 'audio/wav,audio/x-wav,audio/mpeg,audio/flac,audio/ogg,.wav,.mp3,.flac,.ogg'

const EXT_RE = /\.(wav|mp3|flac|ogg)$/i
const MIME_OK = new Set([
  'audio/wav',
  'audio/x-wav',
  'audio/wave',
  'audio/mpeg',
  'audio/mp3',
  'audio/flac',
  'audio/x-flac',
  'audio/ogg',
  'application/ogg'
])

export interface AudioFileCheck {
  ok: boolean
  errorKey?: string
  durationSec?: number | null
}

/** 同步基础校验：空文件 / 类型 / 大小。通过返回空串。 */
export function checkAudioFileBasics(file: File | null | undefined): string {
  if (!file || file.size === 0) return 'ai.lid.emptyFile'
  const nameOk = EXT_RE.test(file.name || '')
  const mime = (file.type || '').toLowerCase()
  if (!nameOk && !MIME_OK.has(mime)) return 'ai.lid.badType'
  if (file.size > AUDIO_UPLOAD_MAX_BYTES) return 'ai.lid.tooLarge'
  return ''
}

/** 尝试读取音频时长（秒）；读不到或超时返回 null（不阻塞上传，交由后端校验）。 */
export function probeAudioDuration(file: File): Promise<number | null> {
  return new Promise((resolve) => {
    if (typeof window === 'undefined' || typeof URL === 'undefined' || !URL.createObjectURL) {
      resolve(null)
      return
    }
    let url = ''
    let done = false
    const audio = new Audio()
    let timer: ReturnType<typeof setTimeout> | null = null
    const finish = (value: number | null) => {
      if (done) return
      done = true
      if (timer) clearTimeout(timer)
      audio.onloadedmetadata = null
      audio.onerror = null
      try {
        audio.src = ''
      } catch {
        /* ignore */
      }
      if (url) URL.revokeObjectURL(url)
      resolve(value)
    }
    try {
      url = URL.createObjectURL(file)
      timer = setTimeout(() => finish(null), 4000)
      audio.preload = 'metadata'
      audio.onloadedmetadata = () => {
        const d = audio.duration
        finish(Number.isFinite(d) && d > 0 ? d : null)
      }
      audio.onerror = () => finish(null)
      audio.src = url
    } catch {
      finish(null)
    }
  })
}

export async function validateAudioFile(file: File | null | undefined): Promise<AudioFileCheck> {
  const basic = checkAudioFileBasics(file)
  if (basic || !file) return { ok: false, errorKey: basic || 'ai.lid.emptyFile' }
  const durationSec = await probeAudioDuration(file)
  if (durationSec != null && durationSec > AUDIO_UPLOAD_MAX_SECONDS + 0.05) {
    return { ok: false, errorKey: 'ai.lid.audioTooLong', durationSec }
  }
  return { ok: true, durationSec }
}