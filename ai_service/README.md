# 搭把手本地 AI 服务（ai_service）

本地语种识别（LID）+ FunASR 语音识别 + Ollama（Qwen3）客服封装。统一入口监听 `127.0.0.1:8000`，
只供本机 Java 后端调用，不暴露公网。

- ASR **只用本地 FunASR**，不使用 Whisper 或任何备用 ASR，也不会自动降级到其他引擎。
- LID 分两条路径：**文本**走规则引擎（字符集判定 + 拉丁语种词表打分，不依赖权重）；**音频**走声学模型
  （`w2v_base_lid15_v2`，wav2vec2-base + mean pooling + GELU + 15 类线性头，15 语种闭集）。
- Python 环境固定：`D:\Anaconda\envs\SDXX\python.exe`（conda 环境 `SDXX`）。

## 1. 目录结构

```
ai_service/
├── main.py                     统一 FastAPI 入口（/health、/api/lid、/api/lid/audio、/api/asr、/api/chat）
├── common/                     配置(.env+环境变量)、日志、错误码、健康检查
├── lid_service/                文本 LID + 声学 LID：app.py(路由) service.py acoustic.py text_lid.py profiles.py schemas.py config.py
├── asr_service/                FunASR：app.py(路由) service.py pool.py audio_utils.py schemas.py config.py
├── ollama_service/             Ollama 封装：client.py prompt_builder.py schemas.py app.py
├── scripts/                    start_all.ps1/.bat  start_lid.bat  start_asr.bat  check_env.bat/.py
├── tests/                      单元测试（unittest，64 条）
├── models/                     FunAudioLLM/Fun-ASR-MLT-Nano-2512、w2v_base_lid15_v2/ckpt_best.pt（声学 LID 权重）
├── vendor/FunASR/              FunASR 源码（sys.path 注入，不 pip 安装）
├── requirements.txt  .env.example  .gitignore  README.md
```

> `models/` 与 `vendor/` 体积大（约 2.7 GB），已在 `.gitignore` 忽略，不入库。

## 2. 安装依赖

```powershell
D:\Anaconda\envs\SDXX\python.exe -m pip install -r D:\DOCUMENT\shcool_class\Intellegent_system\Final_exam\project\ai_service\requirements.txt
```

## 3. 配置

复制 `.env.example` 为 `.env`（已在 `.gitignore`）。优先级：**真实环境变量 > `.env` > 代码默认值**；相对路径以 `ai_service/` 为基准。

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `AI_HOST` / `AI_PORT` | `127.0.0.1` / `8000` | 监听地址，端口被占可用环境变量覆盖 |
| `LOG_LEVEL` | `INFO` | 日志级别 |
| `LID_CONFIDENCE` | `0.55` | 文本 LID 置信阈值，低于则返回「未识别」（空 code） |
| `LID_MAX_CHARS` | `1000` | 文本长度上限 |
| `LID_ACOUSTIC_ENABLED` | `true` | 是否启用声学 LID（音频）；关闭后 `/api/lid/audio` 返回 503 |
| `LID_CHECKPOINT` | `models/w2v_base_lid15_v2/ckpt_best.pt` | 声学 LID 权重路径（相对 `ai_service/`） |
| `LID_DEVICE` | `auto` | 声学 LID 设备：`auto`（有 CUDA 用 GPU，否则 CPU）/ `cpu` / `cuda` |
| `LID_WINDOW_SECONDS` / `LID_HOP_SECONDS` | `5.0` / `1.0` | 滑窗长度 / 步长（秒） |
| `LID_MIN_SECONDS` | `0.5` | 最短音频时长，太短返回 `LID_AUDIO_TOO_SHORT` |
| `LID_ACOUSTIC_CONFIDENCE` | `0.6` | 声学 LID 整段平均置信阈值 |
| `LID_MIN_MARGIN` | `0.15` | 声学 LID top1-top2 间隔阈值 |
| `LID_MIN_WINDOW_AGREEMENT` | `0.5` | 声学 LID 窗口一致率阈值（三项同时达标才认定语种） |
| `ASR_MAX_BYTES` / `ASR_MAX_SECONDS` | `10485760` / `30` | 上传大小 / 时长上限 |
| `ASR_DEVICE` | `auto` | `auto` / `cpu` / `cuda` |
| `FUNASR_SOURCE_DIR` | `vendor/FunASR` | FunASR 源码目录 |
| `FUNASR_MODEL_DIR` | `models/FunAudioLLM/Fun-ASR-MLT-Nano-2512` | 模型目录 |
| `OLLAMA_BASE_URL` | `http://127.0.0.1:11434` | 本机 Ollama |
| `OLLAMA_MODEL` | `qwen3:4b` | 模型标签，必须与 `ollama list` 一致 |
| `OLLAMA_MAX_TOKENS` | `1536` | `qwen3:4b` 是思考型模型，需同时覆盖思考 + 答复 |
| `OLLAMA_THINK` | `true` | `true` 时 Ollama 把思考放进 `message.thinking`，服务只取 `message.content` |

## 4. 启动

```powershell
# 方式一：脚本
project\ai_service\scripts\start_all.bat        # 或 start_all.ps1
# 方式二：手动
cd project\ai_service
D:\Anaconda\envs\SDXX\python.exe -m uvicorn main:app --host 127.0.0.1 --port 8000 --workers 1
```

- `--workers 1`：每个 worker 都会加载一份 FunASR 权重，不要改。
- 可选独立调试端口：`start_lid.bat`（8101）、`start_asr.bat`（8102），默认不启用。
- 首次 ASR 调用需加载 FunASR 权重（实测约 160 秒），之后约 0.5 秒；Java 侧 ASR 读超时应 ≥ 240 秒。

环境自检：

```powershell
project\ai_service\scripts\check_env.bat
```

## 5. 接口

成功响应直接返回数据对象；失败统一 `{"code","message","messageEn","detail"}`。

### GET /health

```json
{"status":"UP","service":"helpinghand-ai-service","version":"2.0.0",
 "checks":{"lid":{"status":"UP"},"asr":{"status":"UP","model":"Fun-ASR-MLT-Nano-2512"},"ollama":{"status":"UP","model":"qwen3:4b"}}}
```

任一依赖不可用时 `status=DEGRADED`，对应项 `DOWN` 并给出缺失文件/原因（HTTP 仍 200）。

### POST /api/lid

```json
// 请求
{"text": "明天能来修水管吗"}
// 响应 200
{"languageCode":"zh","languageName":"中文","confidence":0.95,
 "raw":{"method":"script","low_confidence":false,"topk":[],"chars":8}}
```
未识别时 `languageCode=""`、`languageName=""`（HTTP 200）。错误：`LID_EMPTY_TEXT`(400)、`LID_TEXT_TOO_LONG`(400)。

### POST /api/lid/audio（声学 LID）

`multipart/form-data`：`file`（WAV/MP3/FLAC/OGG，≤10 MiB、≤30 秒）。

- 模型：`w2v_base_lid15_v2/ckpt_best.pt`（wav2vec2-base 12 层 + mean pooling + Linear(768→256) + GELU + Linear(256→19)，
  取后 15 维为 15 个语种）。权重来自原 fairseq 训练，本服务用 `transformers.Wav2Vec2Model` 还原同一计算图
  （`lid_service/acoustic.py`），不依赖 fairseq；在 `data_lid_v2` valid 集（380 条）实测准确率 **353/380 = 0.9289**，
  与 checkpoint `valid_acc=0.9289` 一致。
- 滑窗：5s 窗 / 1s 跳（短音频补零到一窗、长音频补尾窗），逐窗 softmax 后对窗平均。

```json
{"languageCode":"en","languageName":"English","confidence":1.0,
 "raw":{"engine":"wav2vec2-lid15","method":"acoustic","model":"ckpt_best",
        "topk":[["en",1.0],["hi",0.0],["zh",0.0],["ko",0.0],["yue",0.0]],
        "numWindows":1,"windowAgreement":1.0,"margin":1.0,"durationSec":3.009,"lowConfidence":false}}
```

置信度 / 间隔 / 窗口一致率任一项不达标时返回 200，但 `languageCode=""`、`languageName=""`、
`raw.lowConfidence=true`（前端显示「未识别」并提供重试）。

| 场景 | HTTP | code |
| --- | --- | --- |
| 空文件 | 400 | `LID_EMPTY_FILE` |
| >10 MiB | 413 | `LID_TOO_LARGE` |
| 非 WAV/MP3/FLAC/OGG | 415 | `LID_BAD_FORMAT` |
| >30 秒 | 422 | `LID_TOO_LONG` |
| <0.5 秒 | 422 | `LID_AUDIO_TOO_SHORT` |
| 静音 / 无有效音频 | 422 | `LID_AUDIO_UNUSABLE` |
| 权重或依赖缺失 / 未启用 | 503 | `LID_MODEL_MISSING` / `LID_UNAVAILABLE` |
| 推理失败 | 503 | `LID_INFERENCE_FAILED` |

### POST /api/asr

`multipart/form-data`：`file`（WAV/MP3/FLAC/OGG，≤10 MiB、≤30 秒）、`language`（`auto` 或 `zh/en/ja/...`）。

```json
{"text":"How do I reset my password?","duration":3.009,
 "language":{"languageCode":"en","languageName":"English"},
 "engine":"funasr","model":"Fun-ASR-MLT-Nano-2512","latencyMs":482.9}
```

| 场景 | HTTP | code |
| --- | --- | --- |
| 空文件 | 400 | `ASR_EMPTY_FILE` |
| >10 MiB | 413 | `ASR_TOO_LARGE` |
| 非 WAV/MP3/FLAC/OGG | 415 | `ASR_BAD_FORMAT` |
| >30 秒 | 422 | `ASR_TOO_LONG` |
| 静音/无文字 | 422 | `ASR_UNUSABLE` |
| 模型/源码缺失 | 503 | `ASR_MODEL_MISSING` |
| 推理失败 | 503 | `ASR_INFERENCE_FAILED` |

### POST /api/chat（SSE，可选调试）

请求 `{"text":"我想发布一个悬赏","languageCode":"zh","languageName":"中文","history":[...]}`；
事件 `meta → delta* → done / error`。Java 后端默认直连 Ollama，不依赖此路由。

## 6. 测试

```powershell
cd project\ai_service
D:\Anaconda\envs\SDXX\python.exe -m unittest discover -s tests -v
```

覆盖：15 个语种文本 LID、边界（空/数字/emoji/超长）、LID 接口、音频 LID 上传校验/阈值/错误码与滑窗工具、ASR 校验与错误码（mock 模型池）、健康检查、`文字（语种）` 格式与历史裁剪。