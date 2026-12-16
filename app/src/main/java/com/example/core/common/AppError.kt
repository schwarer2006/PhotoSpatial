package com.example.core.common

enum class ErrorSeverity {
    INFO, WARNING, CRITICAL
}

enum class ErrorCode {
    INVALID_PROJECT_NAME,
    PROJECT_NOT_FOUND,
    PROJECT_STORAGE_FAILED,
    DATABASE_ERROR,
    PATH_TRAVERSAL_BLOCKED,
}

data class AppError(
    val code: ErrorCode,
    val technicalMessage: String,
    val severity: ErrorSeverity,
    val recoverable: Boolean = true,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val error: AppError) : UiState<Nothing>
}
