# Модели Songlynx

Скачиваются приложением при первом запуске, проверка по размеру и
SHA-256, хранятся в `Download/SongPress/models` на устройстве.

## Turbo 2B Q4 (по умолчанию, ACE-Step 1.5, MIT)

| Файл | Размер, Б | SHA-256 |
|---|---|---|
| acestep-v15-turbo-Q4_K_M.gguf | 1 445 710 272 | 55b4d8514850f3d0f82536f37e99673aaf48df802b5ae5b153eea32a2e2daa5e |
| Qwen3-Embedding-0.6B-Q8_0.gguf | 784 144 960 | 972f23255e46adfe744a0eb9a0039f3c63988f65753b0968d776e8b27168c321 |
| vae-BF16.gguf | 337 420 928 | 0599862ac5d15cd308e1d2e368373aea6c02e25ebd1737ad4a4562a0901b0ef8 |

## XL Turbo Q4 (опционально, нужно 12+ ГБ RAM)

| Файл | Размер, Б | SHA-256 |
|---|---|---|
| acestep-v15-xl-turbo-Q4_K_M.gguf | 2 989 922 688 | 13c2611fb48bd52050affb599aa20afd793b2b36de6582b12d84a452ded3fa86 |

Энкодер и VAE общие с Turbo 2B.

## План: Magenta RealTime 2 Small (CC BY 4.0, Google DeepMind)

GGUF Q8_0 ~1.24 ГБ, инструментал. Добавится после host-пруфа и
NDK-порта; атрибуция по CC BY 4.0 обязательна.

## Зеркало моделей

Планируется зеркало в Releases этого репозитория (файлы <2 GiB,
манифест с SHA-256 и лицензиями), чтобы скачивание не зависело от
сторонних репозиториев. XL DiT (2.78 GiB) в один ассет не влезает.
