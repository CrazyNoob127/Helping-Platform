"""声学语种识别（wav2vec2，15 语种闭集）。

加载 ``models/w2v_base_lid15_v2/ckpt_best.pt``（wav2vec_classification：wav2vec2-base 特征 +
mean pooling + Linear(768→256) + GELU + Linear(256→19)，取后 15 维为 15 个语种）。

实现说明
--------
- 原训练代码基于 fairseq，但当前机器没有 fairseq 源码/依赖；
  这里用 ``transformers.Wav2Vec2Model`` 还原同一计算图，把 checkpoint 的
  ``w2v_encoder.w2v_model.*`` 权重逐项映射到 HF 的 ``Wav2Vec2Model``，
  池化头 ``pooling_layer.linear / projection`` 用普通张量计算。
- 已验证还原正确：在 ``data_lid_v2`` valid 集（380 条 5s 音频）上准确率
  353/380 = 0.9289，与 checkpoint 中 ``valid_acc=0.9289`` 完全一致。
- 窗口策略沿用旧版：5s 窗、1s 跳、短音频补零到一窗、长音频补贴尾窗；
  逐窗 softmax 后对窗平均，同时给出 top-k、窗口一致率与 top1-top2 间隔。

模块导入时不加载 torch / transformers，便于单测与环境自检；首次推理时懒加载。
"""

from __future__ import annotations

import logging
import threading
from dataclasses import dataclass
from pathlib import Path

import numpy as np

logger = logging.getLogger(__name__)

# wav2vec2-base 特征提取器结构（与 w2v_base_lid15_v2 checkpoint 一致）
_CONV_KERNELS: tuple[int, ...] = (10, 3, 3, 3, 3, 2, 2)
_CONV_STRIDES: tuple[int, ...] = (5, 2, 2, 2, 2, 2, 2)
_CONV_DIMS: tuple[int, ...] = (512, 512, 512, 512, 512, 512, 512)
_SPECIAL_TOKENS = 4  # fairseq 词典里语种标签前的 <s> </s> <pad> <unk>


class AcousticLidError(RuntimeError):
    """声学 LID 失败；``kind`` 用于映射到对外错误码。

    kind: ``missing``（模型/依赖缺失或加载失败）、``too_short``、``unusable``、``inference``
    """

    def __init__(self, message: str, kind: str = "inference") -> None:
        self.kind = kind
        super().__init__(message)


@dataclass(frozen=True)
class AcousticLidConfig:
    checkpoint: Path
    device: str = "auto"
    sample_rate: int = 16000
    window_seconds: float = 5.0
    hop_seconds: float = 1.0
    min_seconds: float = 0.5
    max_seconds: float = 30.0
    batch_windows: int = 8


@dataclass(frozen=True)
class AcousticLidResult:
    """单段音频的声学 LID 输出（尚未做阈值判定）。"""

    top1_label: str              # 模型原始标签（ISO-639-3，如 cmn/eng）
    confidence: float            # 整段音频的平均后验概率（top1）
    margin: float                # top1 - top2 的平均后验差
    topk: tuple[tuple[str, float], ...]
    num_windows: int
    window_agreement: float      # 各窗独立 argmax 与整段结论的一致率
    duration_sec: float


def make_windows(audio: np.ndarray, sample_rate: int, window_seconds: float, hop_seconds: float) -> list[np.ndarray]:
    """按配置切窗；短音频补到一窗，长音频按 hop 滑窗并补尾窗。"""
    frame = max(1, int(round(window_seconds * sample_rate)))
    hop = max(1, int(round(hop_seconds * sample_rate)))
    if audio.size <= frame:
        return [audio]
    windows = [audio[i : i + frame] for i in range(0, audio.size - frame + 1, hop)]
    covered = (len(windows) - 1) * hop + frame
    if covered < audio.size:
        windows.append(audio[-frame:])
    return windows


def conv_out_len(num_samples: int) -> int:
    """与 wav2vec2 特征提取器一致的输出帧数（pad=0）。"""
    length = int(num_samples)
    for kernel, stride in zip(_CONV_KERNELS, _CONV_STRIDES):
        length = (length - kernel) // stride + 1
        if length <= 0:
            return 0
    return length


def _convert_state_dict(sd: dict) -> tuple[dict, int]:
    """把 fairseq wav2vec_classification 的 state_dict 映射到 HF Wav2Vec2Model 键名。

    返回 (新 state_dict, encoder 层数)。缺键直接抛 KeyError，交由调用方转成模型缺失错误。
    """
    prefix = "w2v_encoder.w2v_model."
    new: dict[str, object] = {}

    for i in range(7):
        new[f"feature_extractor.conv_layers.{i}.conv.weight"] = sd[
            prefix + f"feature_extractor.conv_layers.{i}.0.weight"
        ]
    # 第 0 层带 GroupNorm(out_c, out_c) 仿射参数；第 1~6 层无归一化
    new["feature_extractor.conv_layers.0.layer_norm.weight"] = sd[
        prefix + "feature_extractor.conv_layers.0.2.weight"
    ]
    new["feature_extractor.conv_layers.0.layer_norm.bias"] = sd[
        prefix + "feature_extractor.conv_layers.0.2.bias"
    ]

    new["feature_projection.projection.weight"] = sd[prefix + "post_extract_proj.weight"]
    new["feature_projection.projection.bias"] = sd[prefix + "post_extract_proj.bias"]
    new["feature_projection.layer_norm.weight"] = sd[prefix + "layer_norm.weight"]
    new["feature_projection.layer_norm.bias"] = sd[prefix + "layer_norm.bias"]

    new["encoder.pos_conv_embed.conv.bias"] = sd[prefix + "encoder.pos_conv.0.bias"]
    new["encoder.pos_conv_embed.conv.parametrizations.weight.original0"] = sd[
        prefix + "encoder.pos_conv.0.weight_g"
    ]
    new["encoder.pos_conv_embed.conv.parametrizations.weight.original1"] = sd[
        prefix + "encoder.pos_conv.0.weight_v"
    ]
    new["encoder.layer_norm.weight"] = sd[prefix + "encoder.layer_norm.weight"]
    new["encoder.layer_norm.bias"] = sd[prefix + "encoder.layer_norm.bias"]

    layer_idx = 0
    while f"{prefix}encoder.layers.{layer_idx}.self_attn.q_proj.weight" in sd:
        s = prefix + f"encoder.layers.{layer_idx}."
        h = f"encoder.layers.{layer_idx}."
        for src, dst in (
            ("self_attn.k_proj", "attention.k_proj"),
            ("self_attn.v_proj", "attention.v_proj"),
            ("self_attn.q_proj", "attention.q_proj"),
            ("self_attn.out_proj", "attention.out_proj"),
        ):
            for w in ("weight", "bias"):
                new[h + dst + "." + w] = sd[s + src + "." + w]
        new[h + "layer_norm.weight"] = sd[s + "self_attn_layer_norm.weight"]
        new[h + "layer_norm.bias"] = sd[s + "self_attn_layer_norm.bias"]
        new[h + "feed_forward.intermediate_dense.weight"] = sd[s + "fc1.weight"]
        new[h + "feed_forward.intermediate_dense.bias"] = sd[s + "fc1.bias"]
        new[h + "feed_forward.output_dense.weight"] = sd[s + "fc2.weight"]
        new[h + "feed_forward.output_dense.bias"] = sd[s + "fc2.bias"]
        new[h + "final_layer_norm.weight"] = sd[s + "final_layer_norm.weight"]
        new[h + "final_layer_norm.bias"] = sd[s + "final_layer_norm.bias"]
        layer_idx += 1
    if layer_idx == 0:
        raise KeyError("encoder.layers.*")
    return new, layer_idx


class AcousticLidRecognizer:
    """声学 LID 推理器：进程内按 checkpoint 单例复用，懒加载，串行推理。"""

    _instances: dict[str, "AcousticLidRecognizer"] = {}
    _instances_lock = threading.Lock()

    def __init__(self, cfg: AcousticLidConfig) -> None:
        self.cfg = cfg
        self._load_lock = threading.Lock()
        self._infer_lock = threading.Lock()
        self._model = None
        self._torch = None
        self._device = None
        self._linear_w = None
        self._linear_b = None
        self._proj_w = None
        self._proj_b = None
        self._labels: list[str] = []
        self._loaded_device = "unloaded"

    @classmethod
    def get(cls, cfg: AcousticLidConfig) -> "AcousticLidRecognizer":
        key = f"{cfg.checkpoint}|{cfg.device}"
        with cls._instances_lock:
            inst = cls._instances.get(key)
            if inst is None:
                inst = cls(cfg)
                cls._instances[key] = inst
            return inst

    @classmethod
    def clear_instances(cls) -> None:
        with cls._instances_lock:
            cls._instances.clear()

    @property
    def device_name(self) -> str:
        return self._loaded_device

    @property
    def labels(self) -> tuple[str, ...]:
        self._load()
        return tuple(self._labels)

    # ---------- 加载 ----------
    def _resolve_device(self, torch):
        requested = (self.cfg.device or "auto").strip().lower()
        if requested == "auto":
            return "cuda" if torch.cuda.is_available() else "cpu"
        if requested.startswith("cuda") and not torch.cuda.is_available():
            raise AcousticLidError("LID 指定了 cuda，但当前环境不可用", kind="missing")
        return requested

    def _load(self) -> None:
        if self._model is not None:
            return
        with self._load_lock:
            if self._model is not None:
                return
            ckpt_path = Path(self.cfg.checkpoint)
            if not ckpt_path.is_file():
                raise AcousticLidError(f"缺少 LID 声学模型文件：{ckpt_path.name}", kind="missing")
            try:
                import torch
                from transformers import Wav2Vec2Config, Wav2Vec2Model
            except Exception as exc:  # 依赖未安装
                raise AcousticLidError(f"LID 运行依赖不可用：{type(exc).__name__}", kind="missing") from exc

            device = self._resolve_device(torch)
            try:
                ckpt = torch.load(str(ckpt_path), map_location="cpu", weights_only=False)
                sd = ckpt["model"]
                labels = [str(x) for x in ckpt["labels"]]
                new_sd, num_layers = _convert_state_dict(sd)

                hidden = int(sd["w2v_encoder.w2v_model.encoder.layers.0.self_attn.q_proj.weight"].shape[0])
                intermediate = int(sd["w2v_encoder.w2v_model.encoder.layers.0.fc1.weight"].shape[0])

                hf_cfg = Wav2Vec2Config(
                    hidden_size=hidden,
                    num_hidden_layers=num_layers,
                    num_attention_heads=12,
                    intermediate_size=intermediate,
                    conv_dim=_CONV_DIMS,
                    conv_kernel=_CONV_KERNELS,
                    conv_stride=_CONV_STRIDES,
                    num_conv_pos_embeddings=128,
                    num_conv_pos_embedding_groups=16,
                    feat_extract_norm="group",
                    feat_proj_dropout=0.0,
                    hidden_dropout=0.0,
                    activation_dropout=0.0,
                    attention_dropout=0.0,
                    final_dropout=0.0,
                    layerdrop=0.0,
                    apply_spec_augment=False,
                    mask_time_prob=0.0,
                    mask_feature_prob=0.0,
                    hidden_act="gelu",
                    conv_bias=False,
                )
                model = Wav2Vec2Model(hf_cfg)
                missing, _unexpected = model.load_state_dict(new_sd, strict=False)
                if missing:
                    raise KeyError(f"missing={missing[:3]}")

                linear_w = sd["pooling_layer.linear.weight"].float()
                linear_b = sd["pooling_layer.linear.bias"].float()
                proj_w = sd["pooling_layer.projection.weight"].float()
                proj_b = sd["pooling_layer.projection.bias"].float()
                offset = int(proj_w.shape[0]) - len(labels)
                if offset < 0 or offset > _SPECIAL_TOKENS:
                    raise ValueError(f"投影维度与标签数不匹配：{proj_w.shape[0]} vs {len(labels)}")

                model.to(device).eval()
                self._torch = torch
                self._device = torch.device(device)
                self._model = model
                self._linear_w = linear_w.to(self._device)
                self._linear_b = linear_b.to(self._device)
                self._proj_w = proj_w[offset:].to(self._device)
                self._proj_b = proj_b[offset:].to(self._device)
                self._labels = labels
                self._loaded_device = device
                logger.info(
                    "声学 LID 已加载：%s（epoch=%s，%d 类，device=%s）",
                    ckpt_path.name,
                    ckpt.get("epoch", "?"),
                    len(labels),
                    device,
                )
            except AcousticLidError:
                raise
            except Exception as exc:  # 权重损坏、键不匹配等
                raise AcousticLidError(f"LID 声学模型加载失败：{type(exc).__name__}: {exc}", kind="missing") from exc

    # ---------- 推理 ----------
    def recognize(self, audio: np.ndarray, duration_sec: float) -> AcousticLidResult:
        """对已预处理的 16k 单声道 float32 音频做识别。

        调用方负责解码 / 重采样 / 静音检查；这里只负责时长校验、切窗、批量推理与后验汇总。
        """
        self._load()
        cfg = self.cfg
        if duration_sec < cfg.min_seconds:
            raise AcousticLidError(
                f"音频太短（{duration_sec:.2f}s < {cfg.min_seconds}s）", kind="too_short"
            )
        torch = self._torch
        assert torch is not None
        window_samples = max(1, int(round(cfg.window_seconds * cfg.sample_rate)))
        windows = make_windows(np.asarray(audio, dtype="float32"), cfg.sample_rate, cfg.window_seconds, cfg.hop_seconds)

        batch_n = max(1, int(cfg.batch_windows))
        all_probs: list[np.ndarray] = []
        with self._infer_lock, torch.inference_mode():
            for start in range(0, len(windows), batch_n):
                chunk = windows[start : start + batch_n]
                max_len = max(int(w.size) for w in chunk)
                max_len = min(window_samples, max_len)
                source = np.zeros((len(chunk), max_len), dtype="float32")
                mask = np.zeros((len(chunk), max_len), dtype="float32")
                for i, w in enumerate(chunk):
                    n = min(int(w.size), max_len)
                    source[i, :n] = w[:n]
                    mask[i, :n] = 1.0
                x = torch.from_numpy(source).to(self._device)
                attn = torch.from_numpy(mask).to(self._device)
                hidden = self._model(input_values=x, attention_mask=attn).last_hidden_state  # [B,T,768]
                frames = hidden.shape[1]
                frame_lens = torch.tensor(
                    [conv_out_len(int(m.sum().item())) for m in mask], device=self._device
                )
                fmask = (torch.arange(frames, device=self._device)[None, :] < frame_lens[:, None]).float()
                pooled = (hidden * fmask[..., None]).sum(dim=1) / fmask.sum(dim=1, keepdim=True).clamp(min=1.0)
                latent = torch.nn.functional.gelu(pooled @ self._linear_w.T + self._linear_b)
                logits = latent @ self._proj_w.T + self._proj_b
                probs = torch.softmax(logits.float(), dim=-1)
                all_probs.append(probs.cpu().numpy())

        probs_np = np.concatenate(all_probs, axis=0) if all_probs else np.zeros((0, len(self._labels)), dtype="float32")
        if probs_np.size == 0:
            raise AcousticLidError("没有可推理的音频窗口", kind="unusable")
        mean_probs = probs_np.mean(axis=0)
        order = np.argsort(-mean_probs)
        top1 = int(order[0])
        top2 = int(order[1]) if len(order) > 1 else top1
        per_window = probs_np.argmax(axis=-1)
        agreement = float((per_window == top1).mean())
        topk = tuple(
            (self._labels[int(i)], round(float(mean_probs[int(i)]), 4)) for i in order[:5]
        )
        return AcousticLidResult(
            top1_label=self._labels[top1],
            confidence=round(float(mean_probs[top1]), 4),
            margin=round(float(mean_probs[top1] - mean_probs[top2]), 4),
            topk=topk,
            num_windows=len(windows),
            window_agreement=round(agreement, 3),
            duration_sec=round(float(duration_sec), 3),
        )