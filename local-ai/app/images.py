"""Подбор картинок к слайдам: мультиязычная CLIP (ONNX int8) сравнивает русский текст слайда с картинками.

Банки изображений ищут по словам в названии файла и на абстрактные темы находят случайные фото.
Модель смотрит на саму картинку: оценка — косинус векторов текста и картинки (у CLIP обычно 0,15–0,35).
"""
from __future__ import annotations

import io
import json
from pathlib import Path

import numpy as np
import onnxruntime as ort
from PIL import Image
from tokenizers import Tokenizer


class ImageRanker:
    def __init__(self, directory: Path):
        meta_file = directory / "meta.json"
        if not meta_file.exists():
            raise FileNotFoundError(meta_file)
        self.meta = json.loads(meta_file.read_text(encoding="utf-8"))
        self.name = self.meta.get("name", "clip")
        options = ort.SessionOptions()
        options.intra_op_num_threads = 2
        self.text_session = ort.InferenceSession(str(directory / "text.onnx"), options,
                                                 providers=["CPUExecutionProvider"])
        self.image_session = ort.InferenceSession(str(directory / "image.onnx"), options,
                                                  providers=["CPUExecutionProvider"])
        self.tokenizer = Tokenizer.from_file(str(directory / "tokenizer.json"))
        self.max_tokens = int(self.meta.get("max_tokens", 77))
        self.tokenizer.enable_truncation(self.max_tokens)
        self.size = int(self.meta.get("image_size", 224))
        self.mean = np.array(self.meta["mean"], dtype=np.float32).reshape(3, 1, 1)
        self.std = np.array(self.meta["std"], dtype=np.float32).reshape(3, 1, 1)

    def embed_text(self, texts: list[str]) -> np.ndarray:
        encodings = self.tokenizer.encode_batch(texts)
        length = max(len(e.ids) for e in encodings)
        ids = np.zeros((len(texts), length), dtype=np.int64)
        mask = np.zeros((len(texts), length), dtype=np.int64)
        for row, encoding in enumerate(encodings):
            ids[row, :len(encoding.ids)] = encoding.ids
            mask[row, :len(encoding.ids)] = 1
        return self.text_session.run(None, {"input_ids": ids, "attention_mask": mask})[0]

    def _pixels(self, data: bytes) -> np.ndarray:
        image = Image.open(io.BytesIO(data)).convert("RGB")
        # как в CLIPProcessor: короткая сторона → size, затем центральный квадрат
        scale = self.size / min(image.size)
        image = image.resize((max(self.size, round(image.width * scale)), max(self.size, round(image.height * scale))),
                             Image.BICUBIC)
        left = (image.width - self.size) // 2
        top = (image.height - self.size) // 2
        image = image.crop((left, top, left + self.size, top + self.size))
        array = np.asarray(image, dtype=np.float32).transpose(2, 0, 1) / 255.0
        return (array - self.mean) / self.std

    def embed_images(self, images: list[bytes]) -> tuple[np.ndarray, list[bool]]:
        """Векторы картинок; нечитаемые картинки помечаются False и получают нулевой вектор."""
        pixels, ok = [], []
        for data in images:
            try:
                pixels.append(self._pixels(data))
                ok.append(True)
            except Exception:  # noqa: BLE001 — битый файл не должен ронять весь запрос
                pixels.append(np.zeros((3, self.size, self.size), dtype=np.float32))
                ok.append(False)
        vectors = self.image_session.run(None, {"pixel_values": np.stack(pixels).astype(np.float32)})[0]
        return vectors, ok

    def rank(self, texts: list[str], images: list[bytes]) -> list[float | None]:
        """Оценка каждой картинки: максимум сходства с любым из текстов (заголовок, тезисы, запрос)."""
        text_vectors = self.embed_text([t for t in texts if t.strip()] or [" "])
        image_vectors, ok = self.embed_images(images)
        scores = (image_vectors @ text_vectors.T).max(axis=1)
        return [round(float(score), 4) if good else None for score, good in zip(scores, ok)]
