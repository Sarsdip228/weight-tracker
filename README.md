# WeightTracker

[![Android CI](https://github.com/Sarsdip228/weight-tracker/actions/workflows/android-ci.yml/badge.svg)](https://github.com/Sarsdip228/weight-tracker/actions/workflows/android-ci.yml)

Android-приложение для учёта веса и тренировок на Kotlin + Jetpack Compose.  
Локальный трекер без аккаунтов и облака: все данные хранятся на устройстве, есть экспорт/импорт JSON.

## Возможности

- Ввод веса по датам в календаре
- График веса с периодами: месяц / квартал / год
- Ломаная линия графика с горизонтальной прокруткой
- Цель и прогресс-бар до неё
- Отметки тренировок в календаре и статистика по месяцам
- Экспорт и импорт данных в JSON
- Виджет на рабочий стол с текущим весом и смайликом настроения
- Выбор темы: системная / светлая / тёмная
- Напоминания: несколько дней недели, выбор времени, свой звук из телефона
- Экран загрузки в фирменном стиле

## Стек

- Kotlin
- Jetpack Compose (Material 3)
- SQLite (встроенный `SQLiteOpenHelper`)
- WorkManager (напоминания)
- Android SDK, Gradle (Kotlin DSL)
- GitHub Actions (CI)

## Сборка

```bash
./gradlew assembleDebug