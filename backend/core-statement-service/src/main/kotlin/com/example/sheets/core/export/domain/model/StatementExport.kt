package com.example.sheets.core.export.domain.model

import com.example.sheets.core.common.json.StringMapJsonConverter
import com.example.sheets.core.export.contract.ProviderType
import jakarta.persistence.Column
import jakarta.persistence.Convert
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "statement_exports")
class StatementExport protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @Column(name = "statement_instance_id", nullable = false)
    var statementInstanceId: Long = 0
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "provider_type", nullable = false)
    var providerType: ProviderType = ProviderType.GOOGLE_SHEETS
        protected set

    @Column(name = "external_document_id")
    var externalDocumentId: String? = null
        protected set

    @Column(name = "external_url")
    var externalUrl: String? = null
        protected set

    @Column(name = "provider_status")
    var providerStatus: String? = null
        protected set

    @Column(name = "provider_metadata_json", columnDefinition = "text")
    @Convert(converter = StringMapJsonConverter::class)
    var providerMetadata: Map<String, String>? = null
        protected set

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
        protected set

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
        protected set

    fun updateResult(
        externalDocumentId: String?,
        externalUrl: String?,
        providerStatus: String?,
        metadata: Map<String, String>?,
    ) {
        this.externalDocumentId = externalDocumentId
        this.externalUrl = externalUrl
        this.providerStatus = providerStatus
        this.providerMetadata = metadata
        this.updatedAt = Instant.now()
    }

    companion object {
        fun create(
            statementInstanceId: Long,
            providerType: ProviderType,
        ): StatementExport =
            StatementExport().apply {
                this.statementInstanceId = statementInstanceId
                this.providerType = providerType
                val now = Instant.now()
                this.createdAt = now
                this.updatedAt = now
            }
    }
}
