package com.example.sheets.core.template.domain.model

import com.example.sheets.core.common.InputType
import com.example.sheets.core.common.json.EnumOptionListJsonConverter
import com.example.sheets.core.export.contract.EnumOption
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
import jakarta.persistence.OneToOne
import jakarta.persistence.Table

@Entity
@Table(name = "template_validation_rules")
class TemplateValidationRule protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_column_id", nullable = false)
    var column: TemplateColumn? = null
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "input_type", nullable = false)
    var inputType: InputType = InputType.TEXT
        protected set

    @Column(name = "editable", nullable = false)
    var editable: Boolean = true
        protected set

    @Column(name = "required", nullable = false)
    var required: Boolean = false
        protected set

    @Column(name = "min_value")
    var minValue: Double? = null
        protected set

    @Column(name = "max_value")
    var maxValue: Double? = null
        protected set

    @Column(name = "default_value")
    var defaultValue: String? = null
        protected set

    @Column(name = "error_message")
    var errorMessage: String? = null
        protected set

    @Column(name = "options_json", columnDefinition = "text")
    @Convert(converter = EnumOptionListJsonConverter::class)
    var options: List<EnumOption>? = null
        protected set

    internal fun attachTo(column: TemplateColumn) {
        this.column = column
    }

    companion object {
        @Suppress("LongParameterList")
        fun create(
            inputType: InputType,
            editable: Boolean,
            required: Boolean,
            minValue: Double?,
            maxValue: Double?,
            defaultValue: String?,
            errorMessage: String?,
            options: List<EnumOption>?,
        ): TemplateValidationRule =
            TemplateValidationRule().apply {
                this.inputType = inputType
                this.editable = editable
                this.required = required
                this.minValue = minValue
                this.maxValue = maxValue
                this.defaultValue = defaultValue?.trim()?.takeIf { it.isNotBlank() }
                this.errorMessage = errorMessage?.trim()?.takeIf { it.isNotBlank() }
                this.options = options?.takeIf { it.isNotEmpty() }
            }
    }
}
