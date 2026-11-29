# Файлы собственных моделей

Модели в git не хранятся (вместе ~550 МБ). Они распространяются архивом `skill-check-models-v1.zip`:

| Папка | Что | Размер |
|---|---|---|
| `grader/` | проверка свободных ответов: `model.onnx`, `tokenizer.json`, `tokenizer_config.json`, `meta.json` | 178 МБ |
| `layout/` | разметка сканов статей: `model.onnx`, `meta.json` | 60 КБ |
| `criteria/` | подсказка критериев для Ollama: `st-criteria.gguf`, `Modelfile` | 398 МБ |
| `images/` | подбор картинок к слайдам (мультиязычная CLIP, int8): `text.onnx`, `image.onnx`, `tokenizer.json`, `meta.json` | 226 МБ |

В архиве есть `SHA256SUMS` — контрольные суммы файлов.

## Где взять

Архив выдаёт руководитель проекта (ссылка — в описании PR «Собственные модели ИИ» или в релизе репозитория `models-v1`, если он опубликован). Модели можно и обучить заново — `ml/README.md`.

## Установка

1. Распакуйте архив сюда, в `local-ai/models/`, чтобы получилось `local-ai/models/grader/model.onnx` и т. д. Или в любую папку и укажите её в `.env`: `LOCAL_AI_MODELS_DIR=D:/путь/к/моделям`.
2. Поднимите стек: `docker compose up -d --build`. Сервис `local-ai` подхватит `grader/`, `layout/` и `images/`
   при первом запросе. Папки `images/` нет в архиве `v1` — её собирает `python -m ml.images.export_clip`
   (см. `ml/README.md`). Без неё презентации подбирают картинки по названию файла, как раньше.
3. Подсказка критериев: в `.env` добавьте `APP_AI_LOCAL_LLM_BASE_URL=http://ollama:11434`, затем
   `docker compose --profile local-llm up -d` и
   `docker exec skill-check-ollama ollama create st-criteria -f /models/criteria/Modelfile`.
4. Администратор → «Система → Настройки ИИ»: у функций должно быть состояние «модель готова»; там же выбирается движок.

## Презентации через локальную Ollama

Для презентаций нужна отдельная универсальная модель: `st-criteria` обучена только подсказке критериев.
Существующий OpenAI-совместимый клиент бэкенда поддерживает локальную Ollama без ключа API.
Добавьте в `.env`:

```dotenv
APP_AI_PROVIDER=ollama
APP_AI_BASE_URL=http://ollama:11434/v1
APP_AI_MODEL_PRESENTATION=st-presentation
APP_AI_TIMEOUT_SECONDS=300
APP_AI_PRESENTATION_MAX_SOURCE_CHARS=12000
APP_AI_IMAGE_GENERATION_ENABLED=false
OLLAMA_MEMORY_LIMIT=4g
```

`APP_AI_API_KEY` оставьте пустым. Для трёх специализированных моделей сохраните
`APP_AI_ENGINE_GRADING=local`, `APP_AI_ENGINE_CRITERIA=local`,
`APP_AI_ENGINE_ARTICLE_SCAN=local` и `APP_AI_LOCAL_LLM_BASE_URL=http://ollama:11434`.
Затем из корня проекта выполните:

```sh
docker compose --profile local-llm up -d ollama
docker exec skill-check-ollama ollama pull qwen3:4b
docker cp local-ai/presentation.Modelfile skill-check-ollama:/tmp/presentation.Modelfile
docker exec skill-check-ollama ollama create st-presentation -f /tmp/presentation.Modelfile
docker compose up -d --build backend
```

Модель — Qwen3-4B (около 2,5 ГБ на диске; лимит памяти контейнера — 4 ГБ), план статьи — 2–3 минуты на CPU.
Почему она, а не qwen2.5 — в комментарии `local-ai/presentation.Modelfile`. Qwen3 «рассуждает»; бэкенд просит
у Ollama режим JSON, и ход мыслей в ответ не попадает.
Обновите страницу браузера. Наставник: «Учебный контент → Статьи → Презентация → Составить план».
В статье должно быть не менее 300 символов текста или извлекаемого текста в материалах.
Генерация выполняется на CPU; план можно отредактировать перед сборкой PPTX и PDF.
Генерация изображений отключена, доступны поиск и изображения из материалов статьи.
В статистике план и сборка учитываются как задачи движка `local` («Собственная модель»).
Токены локальной языковой модели показаны для справки и не расходуют месячный лимит внешнего API.
Сама сборка PPTX/PDF не вызывает языковую модель и не использует токены.
Для локальной Ollama выбирайте именно `APP_AI_PROVIDER=ollama`: значение `openai` обозначает внешний совместимый API.
