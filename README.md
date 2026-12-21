<p align="center">
  <img src="assets/songlynx-banner.webp" alt="SongLynx — Local AI songs offline" width="100%">
</p>

# Songlynx

**Локальные AI-песни офлайн.** Бесплатное Android-приложение: генерация
музыки и песен с вокалом прямо на телефоне и планшете, без серверов и
подписок. Модели скачиваются один раз и работают офлайн.



## Возможности

- Песни с вокалом и инструментал по описанию стиля и тексту
  (ACE-Step 1.5, DiT-only, движок acestep.cpp / GGML на CPU).
- Длительность до 600 с, темп 40–180 BPM, тональность, seed,
  пресеты, обучение каждой настройке с иллюстрациями.
- Генерация в фоне с уведомлением и оценкой остатка времени.
- Коллекция треков, плеер с waveform, сохранение в папку, шаринг.
- Планы: быстрый инструментал Magenta RealTime 2 Small и гибрид
  по секциям (куплеты ACE-Step + инструментальные вставки Magenta).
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

Список, размеры, SHA-256 и лицензии — [MODELS.md](MODELS.md).
Модели хранятся на устройстве в `Download/SongPress/models`
(историческое имя папки, совместимость с ранними версиями).

## Лицензии

Только свободные движки и веса — [LICENSES.md](LICENSES.md):
ACE-Step и acestep.cpp (MIT), Qwen3-Embedding (Apache 2.0),
Qwen2.5-1.5B-Instruct (Apache 2.0), llama.cpp (MIT),
Segmind Vega (Apache 2.0), stable-diffusion.cpp (MIT),
Magenta RealTime 2 (веса CC BY 4.0, Google DeepMind; код Apache 2.0).
