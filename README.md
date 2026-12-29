# GlitchLab
Фоторедактор необычных глитчей: Smear, Datamosh, RC/Packet Loss, CRT/Frame Tear, Sort/Slice/Bit-crush.
Kotlin + Jetpack Compose (Material 3 Expressive), неразрушающий стек эффектов, маска-кисть,
пресеты, экспорт PNG/JPEG/WEBP через MediaStore.

## Сборка
- CI: GitHub Actions -> workflow "Android Build" -> Artifacts (debug всегда, release при наличии секретов подписи).
- Локально: JDK 17, Android SDK 35. `gradle wrapper --gradle-version 8.11.1`, затем `./gradlew assembleDebug`.

minSdk 26 - AGSL-оверлей на Android 13+ - Dynamic Color на Android 12+.