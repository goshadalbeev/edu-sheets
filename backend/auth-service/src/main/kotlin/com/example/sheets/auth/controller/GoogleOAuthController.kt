package com.example.sheets.auth.controller

import com.example.sheets.auth.service.GoogleOAuthService
import com.example.sheets.auth.service.JwtService
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/auth/google")
class GoogleOAuthController(
    private val googleOAuthService: GoogleOAuthService,
    private val jwtService: JwtService,
    @Value("\${internal.service.secret:}") private val internalSecret: String,
) {
    @GetMapping("/url")
    fun getAuthUrl(
        @RequestHeader("Authorization") authHeader: String,
    ): Map<String, Any> {
        if (!googleOAuthService.isConfigured) {
            return mapOf("configured" to false, "url" to "")
        }
        val userId = extractUserId(authHeader)
        return mapOf("configured" to true, "url" to googleOAuthService.getAuthUrl(userId))
    }

    @GetMapping("/callback")
    fun callback(
        @RequestParam code: String,
        @RequestParam(required = false) state: String?,
        response: HttpServletResponse,
    ) {
        response.contentType = "text/html;charset=UTF-8"
        response.characterEncoding = "UTF-8"
        try {
            requireNotNull(state) { "Missing state parameter — cannot identify user" }
            googleOAuthService.handleCallback(code, state)
            response.writer.write(successHtml())
        } catch (e: Exception) {
            response.status = 400
            response.writer.write(errorHtml(e.message ?: "Неизвестная ошибка"))
        }
    }

    @GetMapping("/status")
    fun getStatus(
        @RequestHeader("Authorization") authHeader: String,
    ): Map<String, Any?> {
        val userId = extractUserId(authHeader)
        return googleOAuthService.getStatus(userId)
    }

    @GetMapping("/token")
    fun getToken(
        @RequestHeader(name = "X-Service-Secret", required = false) providedSecret: String?,
        @RequestParam googleEmail: String,
    ): ResponseEntity<Map<String, Any?>> {
        if (internalSecret.isBlank()) {
            return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(mapOf("error" to "internal_secret_not_configured"))
        }
        if (providedSecret == null || !constantTimeEquals(providedSecret, internalSecret)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()
        }
        val refreshToken = googleOAuthService.getRefreshTokenByGoogleEmail(googleEmail)
        return ResponseEntity.ok(
            mapOf(
                "connected" to (refreshToken != null),
                "refreshToken" to refreshToken,
            ),
        )
    }

    @GetMapping("/account-email")
    fun getAccountEmail(
        @RequestHeader(name = "X-Service-Secret", required = false) providedSecret: String?,
        @RequestParam userEmail: String,
    ): ResponseEntity<Map<String, Any?>> {
        if (internalSecret.isBlank()) {
            return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(mapOf("error" to "internal_secret_not_configured"))
        }
        if (providedSecret == null || !constantTimeEquals(providedSecret, internalSecret)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()
        }
        val googleEmail = googleOAuthService.getGoogleEmailByUserEmail(userEmail)
        return ResponseEntity.ok(
            mapOf(
                "connected" to (googleEmail != null),
                "googleAccountEmail" to googleEmail,
            ),
        )
    }

    @DeleteMapping("/connect")
    fun disconnect(
        @RequestHeader("Authorization") authHeader: String,
    ): Map<String, Any?> {
        val userId = extractUserId(authHeader)
        googleOAuthService.disconnect(userId)
        return mapOf("configured" to googleOAuthService.isConfigured, "connected" to false)
    }

    private fun extractUserId(authHeader: String): Long {
        val token = authHeader.removePrefix("Bearer ").trim()
        return jwtService.extractUserId(token)
    }

    private fun constantTimeEquals(
        a: String,
        b: String,
    ): Boolean {
        if (a.length != b.length) return false
        var result = 0
        for (i in a.indices) result = result or (a[i].code xor b[i].code)
        return result == 0
    }

    private fun successHtml() =
        """
        <!DOCTYPE html>
        <html lang="ru">
        <head>
          <meta charset="utf-8">
          <title>Google — авторизация</title>
          <style>
            body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',sans-serif;
                 text-align:center;padding:60px 40px;color:#1e293b;background:#fafafa}
            .icon{font-size:52px;margin-bottom:16px}
            h2{color:#16a34a;margin:0 0 8px}
            p{color:#64748b;font-size:14px}
          </style>
        </head>
        <body>
          <div class="icon">✅</div>
          <h2>Аккаунт Google подключён</h2>
          <p>Это окно закроется автоматически.</p>
          <script>
            try{window.opener&&window.opener.postMessage({type:'GOOGLE_OAUTH_SUCCESS'},'*')}catch(e){}
            setTimeout(function(){window.close()},1200)
          </script>
        </body>
        </html>
        """.trimIndent()

    private fun errorHtml(message: String) =
        """
        <!DOCTYPE html>
        <html lang="ru">
        <head>
          <meta charset="utf-8">
          <title>Google — ошибка</title>
          <style>
            body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',sans-serif;
                 text-align:center;padding:60px 40px;color:#1e293b;background:#fafafa}
            .icon{font-size:52px;margin-bottom:16px}
            h2{color:#dc2626;margin:0 0 8px}
            p{color:#64748b;font-size:14px;word-break:break-word}
          </style>
        </head>
        <body>
          <div class="icon">❌</div>
          <h2>Ошибка подключения</h2>
          <p>${message.replace("<", "&lt;").replace(">", "&gt;")}</p>
          <script>
            try{window.opener&&window.opener.postMessage({type:'GOOGLE_OAUTH_ERROR',message:'${
            message.replace("'", "\\'").replace("\n", " ")
        }'},'*')}catch(e){}
            setTimeout(function(){window.close()},3000)
          </script>
        </body>
        </html>
        """.trimIndent()
}
