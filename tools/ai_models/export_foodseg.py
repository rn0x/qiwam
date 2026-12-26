# -*- coding: utf-8 -*-
"""Export & int8-quantize the FoodSeg103 DeepLabV3+ (ResNet50) segmentation model.

Source weights: mawiie/foodseg103-deeplabv3plus-resnet50 (MIT, FoodSeg103, 104 classes).
Input : pixel_values [1,3,320,320] RGB float in [0,1] (normalisation is inside the graph)
Output: logits [1,104,160,160] (bilinear downsample of 320x320 logits to keep memory small on phones)
"""
from __future__ import annotations

import io
import json
import time
from pathlib import Path

import numpy as np
import onnx
import onnxruntime as ort
import pandas as pd
import torch
import torch.nn as nn
import torch.nn.functional as F
from PIL import Image
import segmentation_models_pytorch as smp
from onnxruntime.quantization import (
    CalibrationDataReader, CalibrationMethod, QuantFormat, QuantType, quantize_static,
)

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
WORK = HERE / "work"
WORK.mkdir(parents=True, exist_ok=True)
PTH = Path(r"C:\Users\rn0x\AppData\Local\Temp\opencode\qiwam_ai\foodseg\deeplab_r50.pth")
VAL = Path(r"C:\Users\rn0x\AppData\Local\Temp\opencode\qiwam_ai\foodseg\validation.parquet")
ASSET_OUT = ROOT / "app" / "src" / "main" / "assets" / "models" / "foodseg_deeplab_r50_int8.onnx"
SIZE = 320
OUT_SIZE = 160
MEAN = [0.485, 0.456, 0.406]
STD = [0.229, 0.224, 0.225]


class WrappedDeepLab(nn.Module):
    def __init__(self, model: nn.Module, size: int = SIZE, out_size: int = OUT_SIZE):
        super().__init__()
        self.model = model
        self.size = size
        self.out_size = out_size
        self.register_buffer("mean", torch.tensor(MEAN).view(1, 3, 1, 1))
        self.register_buffer("std", torch.tensor(STD).view(1, 3, 1, 1))

    def forward(self, pixel_values):
        x = F.interpolate(pixel_values, size=(self.size, self.size), mode="bilinear", align_corners=False)
        x = (x - self.mean) / self.std
        y = self.model(x)
        return F.interpolate(y, size=(self.out_size, self.out_size), mode="bilinear", align_corners=False)


def eval_onnx(path: Path, df: pd.DataFrame, n: int = 40, input_name: str | None = None):
    sess = ort.InferenceSession(str(path), providers=["CPUExecutionProvider"])
    iname = input_name or sess.get_inputs()[0].name
    oname = sess.get_outputs()[0].name
    sample = df.sample(n=min(n, len(df)), random_state=42)
    inter = np.zeros(104); union = np.zeros(104); present = np.zeros(104)
    correct = 0; total = 0
    t0 = time.time()
    for _, row in sample.iterrows():
        im = Image.open(io.BytesIO(row["image"]["bytes"])).convert("RGB")
        gt_im = Image.open(io.BytesIO(row["label"]["bytes"])).resize((OUT_SIZE, OUT_SIZE), Image.NEAREST)
        gt = np.array(gt_im)
        # Simple letterbox-free resize: same as app preprocessing.
        arr = np.asarray(im.resize((SIZE, SIZE), Image.BILINEAR), dtype=np.float32) / 255.0
        x = arr.transpose(2, 0, 1)[None].astype(np.float32)
        logits = sess.run([oname], {iname: x})[0][0]
        pred = logits.argmax(0)
        for c in range(1, 104):
            gi = gt == c; pi = pred == c
            present[c] += gi.any()
            inter[c] += (gi & pi).sum()
            union[c] += (gi | pi).sum()
        correct += (pred == gt).sum(); total += gt.size
    sel = present > 0
    iou = inter[sel] / np.maximum(union[sel], 1)
    ms = (time.time() - t0) * 1000 / len(sample)
    return float(iou.mean()), float(correct / total), int(sel.sum()), ms


class CalibReader(CalibrationDataReader):
    def __init__(self, df: pd.DataFrame, n: int = 48):
        self.sample = df.sample(n=min(n, len(df)), random_state=7)
        self.it = iter(self.sample.iterrows())
        self.input_name = "pixel_values"
    def get_next(self):
        try:
            _, row = next(self.it)
        except StopIteration:
            return None
        im = Image.open(io.BytesIO(row["image"]["bytes"])).convert("RGB").resize((SIZE, SIZE), Image.BILINEAR)
        arr = np.asarray(im, dtype=np.float32) / 255.0
        return {self.input_name: arr.transpose(2, 0, 1)[None].astype(np.float32)}


def main():
    sd = torch.load(PTH, map_location="cpu")
    base = smp.DeepLabV3Plus(encoder_name="resnet50", encoder_weights=None, in_channels=3, classes=104)
    base.load_state_dict(sd)
    base.eval()
    wrapped = WrappedDeepLab(base).eval()
    dummy = torch.rand(1, 3, SIZE, SIZE)
    fp32_path = WORK / "foodseg_fp32.onnx"
    with torch.no_grad():
        torch.onnx.export(
            wrapped, dummy, str(fp32_path), input_names=["pixel_values"], output_names=["logits"],
            opset_version=17, do_constant_folding=True, dynamic_axes=None,
        )
    print("exported fp32", fp32_path.stat().st_size)
    df = pd.read_parquet(VAL)
    # Parity check on one image
    row = df.iloc[0]
    im = Image.open(io.BytesIO(row["image"]["bytes"])).convert("RGB").resize((SIZE, SIZE), Image.BILINEAR)
    arr = (np.asarray(im, dtype=np.float32) / 255.0).transpose(2, 0, 1)[None]
    with torch.no_grad():
        ty = wrapped(torch.from_numpy(arr.astype(np.float32))).numpy()
    sess = ort.InferenceSession(str(fp32_path), providers=["CPUExecutionProvider"])
    oy = sess.run(None, {"pixel_values": arr.astype(np.float32)})[0]
    print("parity maxdiff", float(np.abs(ty - oy).max()), "argmax match", float((ty.argmax(1) == oy.argmax(1)).mean()))

    t0 = time.time()
    m_fp, pa_fp, cls_fp, ms_fp = eval_onnx(fp32_path, df, n=40)
    print(f"fp32 mIoU={m_fp:.4f} pixacc={pa_fp:.4f} classes={cls_fp} ms={ms_fp:.0f} ({time.time()-t0:.0f}s)")

    # Static int8 quantization (QDQ, per-channel).
    quant_path = WORK / "foodseg_int8.onnx"
    t0 = time.time()
    quantize_static(
        model_input=str(fp32_path), model_output=str(quant_path), calibration_data_reader=CalibReader(df, 40),
        quant_format=QuantFormat.QDQ, activation_type=QuantType.QUInt8, weight_type=QuantType.QInt8,
        per_channel=True, calibrate_method=CalibrationMethod.MinMax, use_external_data_format=False,
    )
    print("quantized", quant_path.stat().st_size, "in", int(time.time() - t0), "s")
    t0 = time.time()
    m_q, pa_q, cls_q, ms_q = eval_onnx(quant_path, df, n=40)
    print(f"int8 mIoU={m_q:.4f} pixacc={pa_q:.4f} classes={cls_q} ms={ms_q:.0f} ({time.time()-t0:.0f}s)")
    # Optional dynamic quantization fallback if static loses much.
    m_fp32 = fp32_path.stat().st_size
    m_int8 = quant_path.stat().st_size
    chosen = "int8" if (m_q >= 0.20 and m_q >= m_fp * 0.80) else "fp32"
    print("chosen", chosen)
    ASSET_OUT.parent.mkdir(parents=True, exist_ok=True)
    if chosen == "int8":
        ASSET_OUT.write_bytes(quant_path.read_bytes())
    else:
        ASSET_OUT.write_bytes(fp32_path.read_bytes())
    report = {
        "source": "mawiie/foodseg103-deeplabv3plus-resnet50 (MIT), FoodSeg103 104 classes",
        "input": [1, 3, SIZE, SIZE], "output": [1, 104, OUT_SIZE, OUT_SIZE],
        "eval": {"n": 40, "metric": "mIoU over classes present in GT (per-pixel on 160x160 masks)"},
        "fp32": {"bytes": m_fp32, "miou": round(m_fp, 4), "pixel_acc": round(pa_fp, 4), "classes": cls_fp, "ms_cpu": round(ms_fp, 1)},
        "int8": {"bytes": m_int8, "miou": round(m_q, 4), "pixel_acc": round(pa_q, 4), "classes": cls_q, "ms_cpu": round(ms_q, 1)},
        "chosen": chosen, "asset_bytes": ASSET_OUT.stat().st_size,
    }
    (ROOT / "docs" / "benchmarks").mkdir(parents=True, exist_ok=True)
    (ROOT / "docs" / "benchmarks" / "phase23_foodseg_eval.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps(report, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
