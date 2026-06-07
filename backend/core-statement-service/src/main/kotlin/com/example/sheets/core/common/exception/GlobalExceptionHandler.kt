package com.example.sheets.core.common.exception

import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import java.time.Instant

@RestControllerAdvice
class GlobalExceptionHandler {
    private val log = LoggerFactory.getLogger(GlobalExceptionHandler::class.java)

    @ExceptionHandler(NotFoundException::class)
    fun handleNotFound(ex: NotFoundException): ResponseEntity<ApiError> = toResponse(HttpStatus.NOT_FOUND, ex.code, ex.message)

    @ExceptionHandler(ConflictException::class)
    fun handleConflict(ex: ConflictException): ResponseEntity<ApiError> = toResponse(HttpStatus.CONFLICT, ex.code, ex.message)

    @ExceptionHandler(ValidationException::class)
    fun handleValidation(ex: ValidationException): ResponseEntity<ApiError> =
        toResponse(HttpStatus.BAD_REQUEST, ex.code, ex.message, ex.violations)

    @ExceptionHandler(TemplateInvalidException::class)
    fun handleTemplateInvalid(ex: TemplateInvalidException): ResponseEntity<ApiError> =
        toResponse(HttpStatus.BAD_REQUEST, ex.code, ex.message, ex.violations)

    @ExceptionHandler(TemplateNotPublishedException::class)
    fun handleTemplateNotPublished(ex: TemplateNotPublishedException): ResponseEntity<ApiError> =
        toResponse(HttpStatus.CONFLICT, ex.code, ex.message)

    @ExceptionHandler(OfferingEmptyException::class)
    fun handleOfferingEmpty(ex: OfferingEmptyException): ResponseEntity<ApiError> = toResponse(HttpStatus.BAD_REQUEST, ex.code, ex.message)

    @ExceptionHandler(ExportAlreadyRunningException::class)
    fun handleExportAlreadyRunning(ex: ExportAlreadyRunningException): ResponseEntity<ApiError> =
        toResponse(HttpStatus.CONFLICT, ex.code, ex.message)

    @ExceptionHandler(GoogleAccountNotConnectedException::class)
    fun handleGoogleNotConnected(ex: GoogleAccountNotConnectedException): ResponseEntity<ApiError> =
        toResponse(HttpStatus.UNPROCESSABLE_ENTITY, ex.code, ex.message)

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleBeanValidation(ex: MethodArgumentNotValidException): ResponseEntity<ApiError> {
        val violations = ex.bindingResult.allErrors.mapNotNull { it.defaultMessage }
        return toResponse(
            HttpStatus.BAD_REQUEST,
            ErrorCode.VALIDATION_FAILED,
            "Validation failed",
            violations,
        )
    }

    @ExceptionHandler(IllegalArgumentException::class)
    fun handleIllegalArgument(ex: IllegalArgumentException): ResponseEntity<ApiError> =
        toResponse(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED, ex.message ?: "Invalid argument")

    @ExceptionHandler(Exception::class)
    fun handleGeneric(ex: Exception): ResponseEntity<ApiError> {
        log.error("Unhandled exception", ex)
        return toResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            ErrorCode.INTERNAL_ERROR,
            ex.message ?: "Internal server error",
        )
    }

    private fun toResponse(
        status: HttpStatus,
        code: ErrorCode,
        message: String?,
        violations: List<String> = emptyList(),
    ): ResponseEntity<ApiError> =
        ResponseEntity.status(status).body(
            ApiError(
                code = code.name,
                message = message ?: status.reasonPhrase,
                violations = violations,
                timestamp = Instant.now(),
            ),
        )
}

data class ApiError(
    val code: String,
    val message: String,
    val violations: List<String>,
    val timestamp: Instant,
)
