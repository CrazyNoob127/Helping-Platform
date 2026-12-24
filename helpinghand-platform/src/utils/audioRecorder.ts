/**
 * 录音工具：麦克风采集 → 16kHz 单声道 16bit PCM → 标准 WAV Blob。
 *
 * 为什么不用 MediaRecorder：浏览器默认产出 webm/opus，本地 FunASR 网关只接受 WAV/MP3/FLAC/OGG；
 * 这里直接输出 WAV，后端按魔数校验即可通过，且无需任何转码依赖。
 *
 * 限制：最长 maxSeconds 秒（默认 30s，与后端 ASR_MAX_SECONDS 对齐），到时自动停止。
 */

export const RECORD_MAX_SECONDS = 30
const TARGET_SAMPLE_RATE = 16000
const BUFFER_SIZE = 4096

export type RecorderErrorKey =
  | 'unsupported'
  | 'denied'
  | 'notFound'
  | 'busy'
  | 'empty'
  | 'unknown'

export class RecorderError extends Error {
  key: RecorderErrorKey
  constructor(key: RecorderErrorKey, message?: string) {
    super(message || key)
    this.name = 'RecorderError'
    this.key = key
  }
}

export interface StartRecordingOptions {
  maxSeconds?: number
  /** 每秒回调已录制秒数 */
  onTick?: (elapsed: number) => void
  /** 到达上限自动停止后回调 WAV */
  onAutoStop?: (blob: Blob) => void
  onError?: (error: RecorderError) => void
}

export interface VoiceRecorderHandle {
  /** 停止并返回 WAV（不足 300ms 或没有有效采样时抛 RecorderError('empty')） */
  stop(): Promise<Blob>
  /** 取消并丢弃数据（不触发 onAutoStop） */
  cancel(): void
  readonly recording: boolean
}

function detectSupport(): boolean {
  if (typeof window === 'undefined' || typeof navigator === 'undefined') return false
  if (!navigator.mediaDevices?.getUserMedia) return false
  const Ctx = window.AudioContext || (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext
  return Boolean(Ctx)
}

function mapGetUserMediaError(error: unknown): RecorderErrorKey {
  const name = (error as { name?: string })?.name || ''
  if (name === 'NotAllowedError' || name === 'SecurityError' || name === 'PermissionDeniedError') return 'denied'
  if (name === 'NotFoundError' || name === 'DevicesNotFoundError') return 'notFound'
  if (name === 'NotReadableError' || name === 'TrackStartError') return 'busy'
  return 'unknown'
}

/** 线性插值重采样为 16k 单声道 */
export function resampleTo16k(input: Float32Array, inputRate: number): Float32Array {
  if (inputRate === TARGET_SAMPLE_RATE || input.length === 0) return input
  const ratio = inputRate / TARGET_SAMPLE_RATE
  const outLength = Math.max(1, Math.round(input.length / ratio))
  const output = new Float32Array(outLength)
  for (let i = 0; i < outLength; i += 1) {
    const pos = i * ratio
    const left = Math.floor(pos)
    const right = Math.min(left + 1, input.length - 1)
    const frac = pos - left
    output[i] = input[left] * (1 - frac) + input[right] * frac
  }
  return output
}

/** Float32 [-1,1] → 16bit PCM WAV（单声道） */
export function encodeWav(samples: Float32Array, sampleRate = TARGET_SAMPLE_RATE): Blob {
  const buffer = new ArrayBuffer(44 + samples.length * 2)
  const view = new DataView(buffer)
  const writeString = (offset: number, text: string) => {
    for (let i = 0; i < text.length; i += 1) view.setUint8(offset + i, text.charCodeAt(i))
  }
  writeString(0, 'RIFF')
  view.setUint32(4, 36 + samples.length * 2, true)
  writeString(8, 'WAVE')
  writeString(12, 'fmt ')
  view.setUint32(16, 16, true)
  view.setUint16(20, 1, true) // PCM
  view.setUint16(22, 1, true) // mono
  view.setUint32(24, sampleRate, true)
  view.setUint32(28, sampleRate * 2, true)
  view.setUint16(32, 2, true)
  view.setUint16(34, 16, true)
  writeString(36, 'data')
  view.setUint32(40, samples.length * 2, true)
  let offset = 44
  for (let i = 0; i < samples.length; i += 1) {
    const s = Math.max(-1, Math.min(1, samples[i]))
    view.setInt16(offset, s < 0 ? s * 0x8000 : s * 0x7fff, true)
    offset += 2
  }
  return new Blob([view], { type: 'audio/wav' })
}

/**
 * 开始录音。resolve 后返回控制句柄；权限被拒绝 / 无麦克风时 reject RecorderError。
 */
export async function startRecording(options: StartRecordingOptions = {}): Promise<VoiceRecorderHandle> {
  if (!detectSupport()) {
    throw new RecorderError('unsupported', 'Audio recording is not supported in this browser')
  }
  const maxSeconds = Math.max(1, options.maxSeconds ?? RECORD_MAX_SECONDS)
  let stream: MediaStream
  try {
    stream = await navigator.mediaDevices.getUserMedia({
      audio: { channelCount: 1, echoCancellation: true, noiseSuppression: true, autoGainControl: true }
    })
  } catch (error) {
    throw new RecorderError(mapGetUserMediaError(error), String((error as Error)?.message || error))
  }

  const AudioCtor = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext
  const context = new AudioCtor()
  let source: MediaStreamAudioSourceNode | null = null
  let processor: ScriptProcessorNode | null = null
  const chunks: Float32Array[] = []
  let totalSamples = 0
  let active = true
  let timer: ReturnType<typeof setInterval> | null = null
  const startedAt = Date.now()

  const cleanup = () => {
    if (timer) {
      clearInterval(timer)
      timer = null
    }
    try {
      processor?.disconnect()
      source?.disconnect()
    } catch {
      // 忽略断开异常
    }
    stream.getTracks().forEach((track) => track.stop())
    if (context.state !== 'closed') {
      context.close().catch(() => undefined)
    }
  }

  const collect = (): Float32Array => {
    const merged = new Float32Array(totalSamples)
    let offset = 0
    for (const chunk of chunks) {
      merged.set(chunk, offset)
      offset += chunk.length
    }
    return resampleTo16k(merged, context.sampleRate)
  }

  const finish = (): Blob => {
    const pcm = collect()
    if (pcm.length < TARGET_SAMPLE_RATE * 0.2) {
      throw new RecorderError('empty')
    }
    return encodeWav(pcm)
  }

  try {
    await context.resume()
  } catch {
    // 部分 Safari 自动 resume，忽略
  }
  source = context.createMediaStreamSource(stream)
  processor = context.createScriptProcessor(BUFFER_SIZE, 1, 1)
  processor.onaudioprocess = (event: AudioProcessingEvent) => {
    if (!active) return
    const input = event.inputBuffer.getChannelData(0)
    // 必须拷贝：inputBuffer 会被复用
    chunks.push(new Float32Array(input))
    totalSamples += input.length
  }
  source.connect(processor)
  // ScriptProcessor 需要连到 destination 才会触发 onaudioprocess；增益置 0 避免回声
  const mute = context.createGain()
  mute.gain.value = 0
  processor.connect(mute)
  mute.connect(context.destination)

  timer = setInterval(() => {
    if (!active) return
    const elapsed = (Date.now() - startedAt) / 1000
    options.onTick?.(elapsed)
    if (elapsed >= maxSeconds) {
      active = false
      cleanup()
      try {
        const blob = finish()
        options.onAutoStop?.(blob)
      } catch (error) {
        options.onError?.(error instanceof RecorderError ? error : new RecorderError('empty'))
      }
    }
  }, 200)

  return {
    get recording() {
      return active
    },
    async stop(): Promise<Blob> {
      if (!active) {
        // 已被自动停止（onAutoStop 已交付结果），此处不再重复交付
        throw new RecorderError('empty')
      }
      active = false
      cleanup()
      await new Promise((resolve) => setTimeout(resolve, 30))
      return finish()
    },
    cancel() {
      if (!active) return
      active = false
      chunks.length = 0
      totalSamples = 0
      cleanup()
    }
  }
}