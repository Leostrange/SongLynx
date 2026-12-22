# Релиз моделей models-v1

Рабочие файлы, которые приложение качает с зеркала GitHub Releases с
тегом [`models-v1`](https://github.com/Leostrange/SongLynx/releases/tag/models-v1).
Прямые ссылки вида:
`https://github.com/Leostrange/SongLynx/releases/download/models-v1/<файл>`

Приложение проверяет размер и SHA-256 независимо от источника.

## Опубликованные ассеты (7 файлов)

| Файл | Назначение | Размер, Б | SHA-256 | Лицензия |
|---|---|---|---|---|
| [acestep-v15-turbo-Q4_K_M.gguf](https://github.com/Leostrange/SongLynx/releases/download/models-v1/acestep-v15-turbo-Q4_K_M.gguf) | DiT Turbo 2B, генерация песен | 1 445 710 272 | `55b4d8514850f3d0f82536f37e99673aaf48df802b5ae5b153eea32a2e2daa5e` | MIT (ACE-Step 1.5) |
| [acestep-v15-sftturbo50-Q4_K_M.gguf](https://github.com/Leostrange/SongLynx/releases/download/models-v1/acestep-v15-sftturbo50-Q4_K_M.gguf) | DiT SFT+Turbo 50/50, опция качества (8 шагов) | 1 445 710 240 | `644059860f92bc71d373f60f618f5d4fb8723d2808b65213444831360222dccd` | MIT (ACE-Step 1.5) |
| [Qwen3-Embedding-0.6B-Q8_0.gguf](https://github.com/Leostrange/SongLynx/releases/download/models-v1/Qwen3-Embedding-0.6B-Q8_0.gguf) | Текстовый энкодер промпта | 784 144 960 | `972f23255e46adfe744a0eb9a0039f3c63988f65753b0968d776e8b27168c321` | Apache 2.0 |
| [vae-BF16.gguf](https://github.com/Leostrange/SongLynx/releases/download/models-v1/vae-BF16.gguf) | VAE декодер аудио | 337 420 928 | `0599862ac5d15cd308e1d2e368373aea6c02e25ebd1737ad4a4562a0901b0ef8` | MIT (ACE-Step 1.5) |
| [magenta-rt2-small-q8_0.gguf](https://github.com/Leostrange/SongLynx/releases/download/models-v1/magenta-rt2-small-q8_0.gguf) | Быстрый инструментал (Magenta RT 2 Small) | 1 326 277 984 | `0b09d7a32bbb0e389fc204dd7be996a5c908699db34fbf0b3eb42f27ae2d3d99` | CC BY 4.0 (Google DeepMind) |
| [qwen2.5-1.5b-instruct-q4_k_m.gguf](https://github.com/Leostrange/SongLynx/releases/download/models-v1/qwen2.5-1.5b-instruct-q4_k_m.gguf) | Опциональная LLM: промпты и тексты | 1 117 320 736 | `6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e` | Apache 2.0 |
| [segmind-vega-q4_0.gguf](https://github.com/Leostrange/SongLynx/releases/download/models-v1/segmind-vega-q4_0.gguf) | Локальная генерация обложек (Q4_0) | 1 640 958 624 | `377018b87b3511cd8c1b9edb1c2be0d2e98d51ac9d335d62aa81159516d0af08` | Apache 2.0 |

Подробнее о лицензиях и атрибуции — в [LICENSES.md](LICENSES.md).

## Почему нет XL Turbo

`acestep-v15-xl-turbo-Q4_K_M.gguf` (2 989 922 688 Б, SHA-256
`13c2611fb48bd52050affb599aa20afd793b2b36de6582b12d84a452ded3fa86`)
превышает лимит одного release asset на GitHub (2 GiB), поэтому одним
файлом в `models-v1` не заливается. XL требует 12+ ГБ RAM и скачивается
напрямую из Hugging Face.
