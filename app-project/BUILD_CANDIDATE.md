# SongLynx 0.3.3-alpha05 (восстановленные исходники) — тестовая сборка

VersionCode 19; minSdk 29, targetSdk 35; arm64-v8a.
Постоянный ключ исходного приложения не предоставлен. Поэтому debug-сборка
использует отдельный applicationId app.songpress.android.debug и тестовую
подпись, устанавливается рядом с установленным приложением, не заменяя его.
Данные старой установки автоматически не переносятся.

Требуются JDK 17 или 21, Gradle 8.9, Android SDK 35, build-tools 35.0.0,
Android NDK 27.2.12479018 и CMake 3.22.1. Запуск из app-project:

    gradle assembleDebug testDebugUnitTest

Сборка по умолчанию использует CPU для обоих движков. Magenta JNI
из ../engine-magenta/arm64-v8a. Для воспроизведения новой библиотеки
см. ../magenta-proof/ndk-port/CMakeLists.txt (Android NDK, arm64-v8a,
ANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON, Release, target songlynx_magenta).
Нативная отмена проверяется на границе кадров; загрузка модели и отдельный
вызов вычислительного графа могут завершаться не мгновенно.

Для Vulkan (опционально; требуется отдельная сборка и проверка устройства):

    gradle assembleDebug -PsonglynxVulkan=true -PvulkanHppInclude=/path/to/include -PspirvHeadersDir=/path/to/cmake -PvulkanGlslc=/path/to/glslc

Модели не встраиваются в APK: пять основных файлов размещены в публичном
https://github.com/Leostrange/SongLynx/releases/tag/models-v1 .
XL — HF, пока без зеркала GitHub.

Не выпускать как стабильное обновление до проверки на реальных устройствах.
