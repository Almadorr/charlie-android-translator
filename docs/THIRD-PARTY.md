# Сторонние зависимости

- Sherpa-ONNX 1.12.40: код проекта Apache-2.0 (https://github.com/k2-fsa/sherpa-onnx). AAR не включён; берётся из официального релиза, проверяется SHA-256. Условия его транзитивных зависимостей нужно сверить перед выпуском APK.
- Whisper Tiny: исходная модель OpenAI (https://github.com/openai/whisper, MIT); конверсия https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny. Модель и словари не включены, перепроверить лицензию конкретной ONNX-конверсии перед перераспространением.
- Cantonese Zipformer 2024-03-13: https://k2-fsa.github.io/sherpa/onnx/pretrained_models/offline-transducer/zipformer-transducer-models.html. На странице модели не найдена явная лицензия именно весов; не зеркалировать и не распространять готовый APK с этими весами до проверки. Скрипт воспроизводимости указывает на официальный upstream для изучения.
- Русская Zipformer: `app/src/main/assets/licenses/ru-zipformer.txt` содержит атрибуцию Vosk/Alpha Cephei, ссылку и фиксированную ревизию. Условия конкретных экспортированных весов требуют проверки перед перераспространением.
- Google ML Kit Translation 17.0.3 — проприетарный SDK, https://developers.google.com/ml-kit/terms и https://developers.google.com/ml-kit/language/translation/translation-terms. Никаких моделей Google и библиотек в архиве. Приложение использует Google Translate; рядом с переводом добавлена атрибуция из официального образца https://docs.cloud.google.com/static/translate/images/text-attribution.png (извлечена целиком первая подпись без изменения знака). Перед выпуском проверить отображение, тексты и правила https://docs.cloud.google.com/translate/attribution.
- Kotlin 1.9.20, Android Gradle Plugin 8.7.3 — подключаются через репозитории сборки; транзитивные зависимости и версии проверить по разрешённому графу Gradle.

Ни один сторонний бинарный артефакт, модель или ключ подписи не входит в исходный комплект. Знак Google не лицензируется как код проекта.
