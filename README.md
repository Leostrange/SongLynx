<p align="center">
  <img src="assets/songlynx-banner.webp" alt="SongLynx — Local AI songs offline" width="100%">
</p>

# Songlynx

**Локальные AI-песни офлайн.** Бесплатное Android-приложение: генерация
музыки и песен с вокалом прямо на телефоне и планшете, без серверов и
подписок. Модели скачиваются один раз и работают офлайн.

*Free offline Android app for local AI music, vocal song, and album cover generation on-device (ARM64) using ACE-Step 1.5 (acestep.cpp / GGML), Qwen2.5-1.5B-Instruct (llama.cpp), Segmind Vega (stable-diffusion.cpp), and Magenta RealTime 2 Small.*

## Скачать

- Последний APK: [Releases](https://github.com/Leostrange/SongLynx/releases/latest) (Android 10+, ARM64)
- Зеркало моделей: [models-v1](https://github.com/Leostrange/SongLynx/releases/tag/models-v1)

## Возможности

- Песни с вокалом и инструментал по описанию стиля и тексту
  (ACE-Step 1.5, DiT-only, движок acestep.cpp / GGML на CPU).
- Длительность до 600 с, темп 40–180 BPM, тональность, seed,
  пресеты, обучение каждой настройке с иллюстрациями.
- Генерация в фоне с уведомлением и оценкой остатка времени.
- Коллекция треков, плеер с waveform, сохранение в папку, шаринг.
- Быстрый инструментал Magenta RealTime 2 Small (нативная библиотека
  `libsonglynx_magenta.so` включена в `0.4.0`, веса опубликованы в `models-v1`).
  В планах — гибридная генерация по секциям (куплеты ACE-Step + инструментальные вставки Magenta).
- Опциональная локальная LLM Qwen2.5-1.5B-Instruct (llama.cpp) для
  генерации промптов стиля и текстов песен офлайн.
- Опциональная локальная генерация обложек треков (Segmind Vega
  Q4_0, движок stable-diffusion.cpp) — обложки создаются на
  устройстве, без серверов.

## Честно о скорости

На CPU телефона генерация занимает минуты, не секунды: декодирование
VAE — больше половины времени. Замеры: 60 с трека ~9 мин на Snapdragon
7s Gen 4, ~17 мин на Dimensity 7400 Ultra; 180 с ~49 мин на Dimensity.

## Модели

Список, размеры, SHA-256 и прямые ссылки — [MODELS.md](MODELS.md) и
[RELEASE_MODELS_V1.md](RELEASE_MODELS_V1.md).
Модели хранятся на устройстве в `Download/SongPress/models`
(историческое имя папки, совместимость с ранними версиями).
Логи диагностики сохраняются в `Download/SongLynx/Logs`.

## Лицензии

Только свободные движки и веса — [LICENSES.md](LICENSES.md):
ACE-Step и acestep.cpp (MIT), Qwen3-Embedding (Apache 2.0),
Qwen2.5-1.5B-Instruct (Apache 2.0), llama.cpp (MIT),
Segmind Vega (Apache 2.0), stable-diffusion.cpp (MIT),
Magenta RealTime 2 (веса CC BY 4.0, Google DeepMind; код Apache 2.0).
