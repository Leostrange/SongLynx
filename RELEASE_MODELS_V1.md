# Релиз моделей models-v1

Рабочие файлы, которые приложение качает при первом запуске.
Способ: GitHub Release с тегом `models-v1`, файлы — release assets
(не в git). Прямые ссылки вида:
`https://github.com/Leostrange/SongLynx/releases/download/models-v1/<файл>`
Приложение проверяет размер и SHA-256 независимо от источника.

## Ассеты

| Файл | Назначение | Размер, Б | SHA-256 |
|---|---|---|---|
| acestep-v15-turbo-Q4_K_M.gguf | DiT Turbo 2B, генерация песен | 1 445 710 272 | 55b4d8514850f3d0f82536f37e99673aaf48df802b5ae5b153eea32a2e2daa5e |
| Qwen3-Embedding-0.6B-Q8_0.gguf | Текстовый энкодер промпта | 784 144 960 | 972f23255e46adfe744a0eb9a0039f3c63988f65753b0968d776e8b27168c321 |
| vae-BF16.gguf | VAE декодер аудио | 337 420 928 | 0599862ac5d15cd308e1d2e368373aea6c02e25ebd1737ad4a4562a0901b0ef8 |

Лицензии: ACE-Step и acestep.cpp — MIT; Qwen3-Embedding — Apache 2.0.
См. LICENSES.md.

## XL Turbo

acestep-v15-xl-turbo-Q4_K_M.gguf — 2 989 922 688 Б, SHA-256
13c2611fb48bd52050affb599aa20afd793b2b36de6582b12d84a452ded3fa86.
Файл больше лимита одного release asset (2 GiB), одним ассетом не
заливается: нужны части ≤1.9 GiB со склейкой в приложении и SHA-256
каждой части и целого файла. XL требует 12+ ГБ RAM, на текущих
устройствах закрыт, поэтому в models-v1 не включён.

## Как залить (вручную, если интеграция недоступна)

1. Репозиторий → Releases → Draft a new release, тег `models-v1`.
2. Прикрепить три .gguf выше как ассеты.
3. Опубликовать. Ссылки появятся по шаблону выше.
