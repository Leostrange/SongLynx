# Модели Songlynx

Скачиваются приложением при первом запуске, проверка по размеру и
SHA-256, хранятся в `Download/SongPress/models` на устройстве.

Все модели размером меньше 2 GiB (7 файлов) уже опубликованы в релизе
[`models-v1`](https://github.com/Leostrange/SongLynx/releases/tag/models-v1)
этого репозитория.

## Turbo 2B Q4 (по умолчанию, ACE-Step 1.5, MIT)

| Файл | Размер, Б | SHA-256 |
|---|---|---|
| [acestep-v15-turbo-Q4_K_M.gguf](https://github.com/Leostrange/SongLynx/releases/download/models-v1/acestep-v15-turbo-Q4_K_M.gguf) | 1 445 710 272 | `55b4d8514850f3d0f82536f37e99673aaf48df802b5ae5b153eea32a2e2daa5e` |
| [Qwen3-Embedding-0.6B-Q8_0.gguf](https://github.com/Leostrange/SongLynx/releases/download/models-v1/Qwen3-Embedding-0.6B-Q8_0.gguf) | 784 144 960 | `972f23255e46adfe744a0eb9a0039f3c63988f65753b0968d776e8b27168c321` |
| [vae-BF16.gguf](https://github.com/Leostrange/SongLynx/releases/download/models-v1/vae-BF16.gguf) | 337 420 928 | `0599862ac5d15cd308e1d2e368373aea6c02e25ebd1737ad4a4562a0901b0ef8` |

## SFT Turbo 50 Q4_K_M (опция качества)

| Файл | Назначение | Размер, Б | SHA-256 |
|---|---|---|---|
| [acestep-v15-sftturbo50-Q4_K_M.gguf](https://github.com/Leostrange/SongLynx/releases/download/models-v1/acestep-v15-sftturbo50-Q4_K_M.gguf) | DiT SFT+Turbo 50/50, 8 шагов | 1 445 710 240 | `644059860f92bc71d373f60f618f5d4fb8723d2808b65213444831360222dccd` |

Квантован нами из BF16 (готового Q4_K_M не существовало), метаданные
`is_turbo` исправлены. Энкодер и VAE общие с Turbo 2B.

## XL Turbo Q4 (опционально, нужно 12+ ГБ RAM)

| Файл | Размер, Б | SHA-256 |
|---|---|---|
| acestep-v15-xl-turbo-Q4_K_M.gguf | 2 989 922 688 | `13c2611fb48bd52050affb599aa20afd793b2b36de6582b12d84a452ded3fa86` |

Энкодер и VAE общие с Turbo 2B. Файл превышает лимит одного release
asset на GitHub (2 GiB), поэтому в `models-v1` не включён и скачивается
из Hugging Face.

## Magenta RealTime 2 Small (CC BY 4.0, Google DeepMind)

Инструментальная генерация. Нативная библиотека `libsonglynx_magenta.so`
уже включена в сборку `0.4.0`, веса опубликованы в `models-v1`.
Атрибуция по CC BY 4.0 обязательна (см. [LICENSES.md](LICENSES.md)).

| Файл | Назначение | Размер, Б | SHA-256 |
|---|---|---|---|
| [magenta-rt2-small-q8_0.gguf](https://github.com/Leostrange/SongLynx/releases/download/models-v1/magenta-rt2-small-q8_0.gguf) | Быстрый инструментал | 1 326 277 984 | `0b09d7a32bbb0e389fc204dd7be996a5c908699db34fbf0b3eb42f27ae2d3d99` |

## Qwen2.5-1.5B-Instruct Q4_K_M (опционально, промпты и тексты)

Локальная LLM для генерации промптов стиля и текстов песен офлайн,
движок `llama.cpp`. Опциональная модель в настройках, скачивается в
`Download/SongPress/models` с проверкой размера и SHA-256.

| Файл | Назначение | Размер, Б | SHA-256 |
|---|---|---|---|
| [qwen2.5-1.5b-instruct-q4_k_m.gguf](https://github.com/Leostrange/SongLynx/releases/download/models-v1/qwen2.5-1.5b-instruct-q4_k_m.gguf) | LLM: промпты стиля и тексты песен | 1 117 320 736 | `6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e` |

Лицензия весов — Apache License 2.0 (Qwen), движок `llama.cpp` — MIT.
Опубликован в релизе `models-v1` этого репозитория.

## Segmind Vega Q4_0 (опционально, обложки треков)

Локальная генерация обложек треков на устройстве, движок
`stable-diffusion.cpp`. Опциональная модель, скачивается в
`Download/SongPress/models` с проверкой размера и SHA-256.
Квантована нами из исходного safetensors (3.29 ГБ) в GGUF Q4_0.

| Файл | Назначение | Размер, Б | SHA-256 |
|---|---|---|---|
| [segmind-vega-q4_0.gguf](https://github.com/Leostrange/SongLynx/releases/download/models-v1/segmind-vega-q4_0.gguf) | Генерация обложек треков локально | 1 640 958 624 | `377018b87b3511cd8c1b9edb1c2be0d2e98d51ac9d335d62aa81159516d0af08` |

Лицензия весов — Apache License 2.0 (Segmind), движок
`stable-diffusion.cpp` — MIT. Опубликован одним release asset в релизе
`models-v1`. Перед публикацией проверены размер и SHA-256 после склейки трёх частей.
