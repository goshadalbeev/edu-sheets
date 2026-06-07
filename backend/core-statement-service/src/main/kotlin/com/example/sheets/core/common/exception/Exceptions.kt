package com.example.sheets.core.common.exception

sealed class CoreException(
    val code: ErrorCode,
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

class NotFoundException(
    message: String,
) : CoreException(ErrorCode.NOT_FOUND, message)

class ConflictException(
    message: String,
) : CoreException(ErrorCode.CONFLICT, message)

class ValidationException(
    message: String,
    val violations: List<String> = emptyList(),
) : CoreException(ErrorCode.VALIDATION_FAILED, message)

class TemplateNotPublishedException(
    message: String,
) : CoreException(ErrorCode.TEMPLATE_NOT_PUBLISHED, message)

class TemplateInvalidException(
    message: String,
    val violations: List<String> = emptyList(),
) : CoreException(ErrorCode.TEMPLATE_INVALID, message)

class OfferingEmptyException(
    message: String,
) : CoreException(ErrorCode.OFFERING_EMPTY, message)

class ExportAlreadyRunningException(
    message: String,
) : CoreException(ErrorCode.EXPORT_ALREADY_RUNNING, message)

class GoogleAccountNotConnectedException(
    message: String,
) : CoreException(ErrorCode.GOOGLE_ACCOUNT_NOT_CONNECTED, message)
