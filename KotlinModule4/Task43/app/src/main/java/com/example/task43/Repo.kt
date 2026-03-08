package com.example.task43

// Модель одного GitHub-репозитория.
// Эти поля соответствуют структуре объектов в github_repos.json.
data class Repo(
    val id: Long,                 // Уникальный id репозитория
    val fullName: String,         // Полное имя, например: JetBrains/kotlin
    val description: String?,     // Описание репозитория
    val stargazersCount: Int,     // Количество звезд
    val language: String?         // Основной язык проекта
)