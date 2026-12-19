# IronLog Android (Kotlin + Jetpack Compose + Material 3 + Room)

## Сборка APK в Android Studio
1. Распакуйте архив и откройте папку `IronLog` в Android Studio (Ladybug / Meerkat и выше, JDK 17).
2. Дождитесь синхронизации Gradle (KSP + Room + Compose BOM 2024.10.01).
3. Выполните `Build -> Build Bundle(s) / APK(s) -> Build APK(s)`.

## Архитектура
- UI: Jetpack Compose + Material 3 (Темная тема по умолчанию + переключатель на светлую)
- БД: Room (SQLite) полностью оффлайн + Database.Callback с 36 русскими упражнениями и 2 шаблонами
- MVVM + Coroutines / StateFlow / SharedFlow
- Графики: кастомный Compose Canvas (1ПМ по Эпли, Макс. вес, Объем, Тренировки в неделю)
- Суперсеты: единая цветная вертикальная полоса, автофокус следующего упражнения, настройка отдыха
