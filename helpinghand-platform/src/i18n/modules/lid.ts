/** 悬赏页「语种识别」与后端 ai.* 错误码文案 */
export default {
  zhCN: {
    lid: {
      title: '语种识别',
      subtitle: '输入或说一句话，自动识别文字与语种',
      inputLabel: '需要识别的文字',
      inputPlaceholder: '例如：明天能来修水管吗',
      recognize: '识别',
      recognizing: '识别中…',
      retry: '重新识别',
      record: '录音',
      recording: '停止录音',
      cancelRecord: '取消',
      transcribing: '正在转写语音…',
      recordingHint: '录音中 {sec} / {max} 秒',
      audioHint: '支持输入文字，也可以录音后自动转写（最长 {max} 秒）',
      resultTitle: '识别结果',
      resultAria: '识别结果：{text}',
      unknown: '未识别',
      unknownHint: '未能判断语种，可重新识别，或直接手动填写沟通语言',
      copy: '复制',
      copied: '已复制',
      clear: '清空',
      cleared: '已清空识别结果',
      suggested: '已自动填入沟通语言「{tag}」，可继续编辑或删除',
      suggestDuplicate: '沟通语言中已有「{tag}」',
      suggestLimit: '沟通语言已达 {max} 个上限，请先删除后再添加「{tag}」',
      suggestTooLong: '「{tag}」超过 {max} 个字符，未自动填入',
      statusRecording: '正在录音',
      statusTranscribing: '正在转写语音，请稍候',
      statusRecognizing: '正在识别语种',
      statusDone: '识别完成：{text}',
      statusFailed: '识别失败：{detail}',
      micDenied: '没有麦克风权限，请在浏览器设置中允许使用麦克风',
      micNotFound: '没有检测到可用的麦克风',
      micBusy: '麦克风被其他程序占用，请稍后重试',
      micUnsupported: '当前浏览器不支持录音，请改用文字输入',
      micEmpty: '录音太短或没有声音，请重新录制',
      micUnknown: '录音失败，请重试或改用文字输入',
      failed: '识别失败，请稍后重试或手动填写沟通语言'
    },
    ai: {
      lid: {
        emptyText: '请输入需要识别语种的文字',
        tooLong: '文字过长，请控制在 1000 字以内',
        unavailable: '语种识别服务暂不可用，可手动填写沟通语言',
        timeout: '语种识别超时，请稍后重试或手动填写',
        badResponse: '语种识别返回异常，请稍后重试'
      },
      asr: {
        emptyFile: '没有收到录音文件，请重新录制',
        tooLarge: '录音过大，请控制在 10MB 以内',
        badType: '录音格式不支持，请使用 WAV、MP3、FLAC、OGG',
        tooLong: '录音过长，请控制在 30 秒以内',
        unusable: '没有识别到清晰语音，请靠近麦克风重试',
        unavailable: '语音识别服务暂不可用，请改用文字输入',
        timeout: '语音识别超时（首次加载模型较慢），请稍后重试或改用文字',
        badResponse: '语音识别返回异常，请稍后重试'
      }
    }
  },
  enUS: {
    lid: {
      title: 'Language detection',
      subtitle: 'Type or say something — the text and its language are detected for you',
      inputLabel: 'Text to detect',
      inputPlaceholder: 'e.g. Could someone fix my sink tomorrow?',
      recognize: 'Detect',
      recognizing: 'Detecting…',
      retry: 'Detect again',
      record: 'Record',
      recording: 'Stop recording',
      cancelRecord: 'Cancel',
      transcribing: 'Transcribing speech…',
      recordingHint: 'Recording {sec} / {max} s',
      audioHint: 'Type your text, or record your voice and let it transcribe (up to {max} s)',
      resultTitle: 'Result',
      resultAria: 'Result: {text}',
      unknown: 'Unrecognized',
      unknownHint: 'Language could not be determined — try again, or fill in the communication language manually',
      copy: 'Copy',
      copied: 'Copied',
      clear: 'Clear',
      cleared: 'Result cleared',
      suggested: 'Added “{tag}” to communication languages — you can still edit or remove it',
      suggestDuplicate: '“{tag}” is already in your communication languages',
      suggestLimit: 'You already have {max} communication languages — remove one before adding “{tag}”',
      suggestTooLong: '“{tag}” exceeds {max} characters and was not added',
      statusRecording: 'Recording',
      statusTranscribing: 'Transcribing speech, please wait',
      statusRecognizing: 'Detecting language',
      statusDone: 'Detected: {text}',
      statusFailed: 'Detection failed: {detail}',
      micDenied: 'Microphone permission was denied. Allow microphone access in your browser settings',
      micNotFound: 'No microphone was found',
      micBusy: 'The microphone is in use by another app. Try again shortly',
      micUnsupported: 'This browser cannot record audio. Please type instead',
      micEmpty: 'The recording is too short or silent. Please record again',
      micUnknown: 'Recording failed. Try again or type instead',
      failed: 'Detection failed. Try again later or fill in the language manually'
    },
    ai: {
      lid: {
        emptyText: 'Enter some text to detect its language',
        tooLong: 'Text is too long. Keep it within 1000 characters',
        unavailable: 'Language detection is unavailable. Please fill in the language manually',
        timeout: 'Language detection timed out. Try again later or fill in the language manually',
        badResponse: 'Language detection returned an unexpected response. Please try again'
      },
      asr: {
        emptyFile: 'No recording received. Please record again',
        tooLarge: 'Recording is too large. Keep it within 10 MB',
        badType: 'Unsupported audio format. Use WAV, MP3, FLAC or OGG',
        tooLong: 'Recording is too long. Keep it within 30 seconds',
        unusable: 'No clear speech detected. Move closer to the microphone and try again',
        unavailable: 'Speech recognition is unavailable. Please type your message instead',
        timeout: 'Speech recognition timed out (the first load is slow). Try again later or type instead',
        badResponse: 'Speech recognition returned an unexpected response. Please try again'
      }
    }
  }
}