package com.example.sheets.core.statement.domain.model

import com.example.sheets.core.common.ColumnKind
import com.example.sheets.core.common.json.StringMapJsonConverter
import jakarta.persistence.Column
import jakarta.persistence.Convert
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table

@Entity
@Table(name = "statement_column_bindings")
class StatementColumnBinding protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "statement_sheet_instance_id", nullable = false)
    var sheet: StatementSheetInstance? = null
        protected set

    @Column(name = "template_column_id", nullable = false)
    var templateColumnId: Long = 0
        protected set

    @Column(name = "binding_key", nullable = false)
    var bindingKey: String = ""
        protected set

    @Column(name = "column_order", nullable = false)
    var columnOrder: Int = 0
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "column_kind", nullable = false)
    var columnKind: ColumnKind = ColumnKind.CONTROL
        protected set

    @Column(name = "title_snapshot", nullable = false)
    var titleSnapshot: String = ""
        protected set

    @Column(name = "editable", nullable = false)
    var editable: Boolean = false
        protected set

    @Column(name = "provider_metadata_json", columnDefinition = "text")
    @Convert(converter = StringMapJsonConverter::class)
    var providerMetadata: Map<String, String>? = null
        protected set

    internal fun attachTo(sheet: StatementSheetInstance) {
        this.sheet = sheet
    }

    fun updateProviderMetadata(metadata: Map<String, String>?) {
        this.providerMetadata = metadata
    }

    fun refreshSnapshot(
        title: String,
        editable: Boolean,
    ): Boolean {
        require(title.isNotBlank()) { "title snapshot must not be blank" }
        val normalizedTitle = title.trim()
        val effectiveEditable =
            when (columnKind) {
                ColumnKind.INDICATOR, ColumnKind.SYSTEM -> false
                else -> editable
            }
        val changed = this.titleSnapshot != normalizedTitle || this.editable != effectiveEditable
        this.titleSnapshot = normalizedTitle
        this.editable = effectiveEditable
        return changed
    }

    companion object {
        @Suppress("LongParameterList")
        fun create(
            templateColumnId: Long,
            bindingKey: String,
            columnOrder: Int,
            columnKind: ColumnKind,
            titleSnapshot: String,
            editable: Boolean,
            providerMetadata: Map<String, String>? = null,
        ): StatementColumnBinding {
            require(bindingKey.isNotBlank()) { "binding_key must not be blank" }
            require(titleSnapshot.isNotBlank()) { "title snapshot must not be blank" }
            val effectiveEditable =
                when (columnKind) {
                    ColumnKind.INDICATOR, ColumnKind.SYSTEM -> false
                    else -> editable
                }
            return StatementColumnBinding().apply {
                this.templateColumnId = templateColumnId
                this.bindingKey = bindingKey.trim()
                this.columnOrder = columnOrder
                this.columnKind = columnKind
                this.titleSnapshot = titleSnapshot.trim()
                this.editable = effectiveEditable
                this.providerMetadata = providerMetadata
            }
        }
    }
}
