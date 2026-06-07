package com.example.sheets.export.interfaces.rest

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
class HealthController {
    @GetMapping("/actuator/health")
    fun health(): Map<String, String> =
        mapOf(
            "status" to "UP",
            "service" to "google-export-service",
        )

    @GetMapping("/api/health")
    fun apiHealth(): Map<String, String> =
        mapOf(
            "status" to "UP",
            "service" to "google-export-service",
            "timestamp" to
                java.time.Instant
                    .now()
                    .toString(),
        )
}
