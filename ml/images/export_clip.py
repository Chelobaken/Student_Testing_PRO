"""Экспорт мультиязычной CLIP для подбора картинок к слайдам (сервис local-ai, папка models/images).

Текст слайда по-русски и картинка-кандидат переводятся в векторы одного пространства; чем ближе векторы,
тем лучше картинка подходит слайду. Текстовая часть — sentence-transformers/clip-ViT-B-32-multilingual-v1
(DistilBERT, дистиллированная под CLIP, понимает русский), картиночная — openai/clip-vit-base-patch32.
Обе части экспортируются в ONNX и квантуются в int8: на процессоре ~50 мс на картинку.

Запуск: python -m ml.images.export_clip [--out local-ai/models/images]
"""
from __future__ import annotations

import argparse
import json
import shutil
from pathlib import Path

import numpy as np
import torch
from onnxruntime.quantization import QuantType, quantize_dynamic
from sentence_transformers import SentenceTransformer
from transformers import CLIPModel

TEXT_MODEL = "sentence-transformers/clip-ViT-B-32-multilingual-v1"
IMAGE_MODEL = "openai/clip-vit-base-patch32"
MAX_TOKENS = 77


class TextEncoder(torch.nn.Module):
    """DistilBERT → mean pooling по маске → Dense 768→512 → нормировка."""

    def __init__(self, sbert: SentenceTransformer):
        super().__init__()
        module = sbert[0]
        self.transformer = getattr(module, "auto_model", None) or getattr(module, "model")
        self.dense = sbert[2].linear

    def forward(self, input_ids, attention_mask):
        hidden = self.transformer(input_ids=input_ids, attention_mask=attention_mask).last_hidden_state
        mask = attention_mask.unsqueeze(-1).to(hidden.dtype)
        pooled = (hidden * mask).sum(1) / mask.sum(1).clamp(min=1e-6)
        vector = self.dense(pooled)
        return torch.nn.functional.normalize(vector, dim=-1)


class ImageEncoder(torch.nn.Module):
    """CLIP ViT-B/32 → проекция 512 → нормировка."""

    def __init__(self, clip: CLIPModel):
        super().__init__()
        self.vision = clip.vision_model
        self.projection = clip.visual_projection

    def forward(self, pixel_values):
        pooled = self.vision(pixel_values=pixel_values).pooler_output
        return torch.nn.functional.normalize(self.projection(pooled), dim=-1)


def export(out: Path) -> None:
    out.mkdir(parents=True, exist_ok=True)
    sbert = SentenceTransformer(TEXT_MODEL, device="cpu")
    clip = CLIPModel.from_pretrained(IMAGE_MODEL).eval()
    text = TextEncoder(sbert).eval()
    image = ImageEncoder(clip).eval()

    tokenizer = sbert.tokenizer
    sample = tokenizer(["Фишинговое письмо"], padding="max_length", truncation=True,
                       max_length=MAX_TOKENS, return_tensors="pt")
    raw_text = out / "text.fp32.onnx"
    raw_image = out / "image.fp32.onnx"
    with torch.no_grad():
        torch.onnx.export(text, (sample["input_ids"], sample["attention_mask"]), raw_text,
                          input_names=["input_ids", "attention_mask"], output_names=["embedding"],
                          dynamic_axes={"input_ids": {0: "batch", 1: "tokens"},
                                        "attention_mask": {0: "batch", 1: "tokens"}, "embedding": {0: "batch"}},
                          opset_version=17, dynamo=False)
        torch.onnx.export(image, (torch.zeros(1, 3, 224, 224),), raw_image,
                          input_names=["pixel_values"], output_names=["embedding"],
                          dynamic_axes={"pixel_values": {0: "batch"}, "embedding": {0: "batch"}},
                          opset_version=17, dynamo=False)
    quantize_dynamic(str(raw_text), str(out / "text.onnx"), weight_type=QuantType.QInt8)
    quantize_dynamic(str(raw_image), str(out / "image.onnx"), weight_type=QuantType.QInt8)
    raw_text.unlink()
    raw_image.unlink()
    for extra in out.glob("*.onnx.data"):
        extra.unlink()

    tokenizer_dir = out / "tokenizer"
    tokenizer.save_pretrained(tokenizer_dir)
    shutil.copy(tokenizer_dir / "tokenizer.json", out / "tokenizer.json")
    shutil.rmtree(tokenizer_dir)

    meta = {
        "name": "clip-multilingual-b32-int8",
        "text_model": TEXT_MODEL,
        "image_model": IMAGE_MODEL,
        "max_tokens": MAX_TOKENS,
        "image_size": 224,
        "mean": [0.48145466, 0.4578275, 0.40821073],
        "std": [0.26862954, 0.26130258, 0.27577711],
    }
    (out / "meta.json").write_text(json.dumps(meta, ensure_ascii=False, indent=2), encoding="utf-8")
    check(out, sbert, clip)


def check(out: Path, sbert: SentenceTransformer, clip: CLIPModel) -> None:
    """ONNX int8 должен давать почти те же векторы, что исходная модель."""
    import onnxruntime as ort

    session = ort.InferenceSession(str(out / "text.onnx"), providers=["CPUExecutionProvider"])
    phrases = ["Фишинговое письмо на экране ноутбука", "Команда поддержки клиентов в офисе"]
    encoded = sbert.tokenizer(phrases, padding=True, truncation=True, max_length=MAX_TOKENS, return_tensors="np")
    onnx_vectors = session.run(None, {"input_ids": encoded["input_ids"].astype(np.int64),
                                      "attention_mask": encoded["attention_mask"].astype(np.int64)})[0]
    reference = sbert.encode(phrases, normalize_embeddings=True)
    similarity = (onnx_vectors * reference).sum(1)
    print("text int8 vs fp32 cosine:", np.round(similarity, 4))
    assert similarity.min() > 0.97, "квантованная текстовая модель слишком отличается от исходной"


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", default="local-ai/models/images")
    export(Path(parser.parse_args().out))
