# Лицензии Songlynx

Приложение бесплатное. Движки и веса — только со свободными лицензиями,
без отчислений, регистрации и порогов выручки.

- **ACE-Step 1.5** (модель генерации песен: DiT, VAE) — MIT License.
- **acestep.cpp** (C++/GGML движок инференса) — MIT License.
- **Qwen3-Embedding-0.6B** (текстовый энкодер) — Apache License 2.0.
- **Qwen2.5-1.5B-Instruct** (опциональная LLM для генерации промптов
  стиля и текстов песен) — Apache License 2.0.
- **llama.cpp** (движок инференса LLM) — MIT License.
- **Segmind Vega** (опциональная модель локальной генерации обложек
  треков, квантование Q4_0 выполнено нами) — Apache License 2.0.
  Автор исходной модели — Segmind; изменения: квантование исходных
  safetensors-весов в GGUF Q4_0. Распространяется как отдельный release asset
  [`segmind-vega-q4_0.gguf`](https://github.com/Leostrange/SongLynx/releases/download/models-v1/segmind-vega-q4_0.gguf).
- **stable-diffusion.cpp** (движок инференса генерации изображений) —
  MIT License.
- **Magenta RealTime 2** (инструментальный генератор, план):
  веса — Creative Commons Attribution 4.0 International (CC BY 4.0),
  автор Google DeepMind; код — Apache License 2.0. При распространении
  квантованных весов указываются автор, лицензия и факт изменений.

Полные тексты лицензий прилагаются к релизам моделей.
