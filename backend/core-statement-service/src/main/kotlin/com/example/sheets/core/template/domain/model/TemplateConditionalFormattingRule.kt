package com.example.sheets.core.template.domain.model

import com.example.sheets.core.common.ApplyScope
import com.example.sheets.core.common.ConditionType
import jakarta.persistence.Column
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
@Table(name = "template_conditional_formatting_rules")
class TemplateConditionalFormattingRule protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_column_id", nullable = false)
    var column: TemplateColumn? = null
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "apply_to", nullable = false)
    var applyTo: ApplyScope = ApplyScope.CELL
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "condition_type", nullable = false)
    var conditionType: ConditionType = ConditionType.EQUAL
        protected set

    @Column(name = "condition_value")
    var conditionValue: String? = null
        protected set

    @Column(name = "text_color")
    var textColor: String? = null
        protected set

    @Column(name = "background_color")
    var backgroundColor: String? = null
        protected set

    @Column(name = "bold")
    var bold: Boolean? = null
        protected set

    @Column(name = "italic")
    var italic: Boolean? = null
        protected set

    @Column(name = "strikethrough")
    var strikethrough: Boolean? = null
        protected set

    @Column(name = "priority", nullable = false)
    var priority: Int = 0
        protected set

    internal fun attachTo(column: TemplateColumn) {
        this.column = column
    }

    companion object {
        @Suppress("LongParameterList")
        fun create(
            applyTo: ApplyScope,
            conditionType: ConditionType,
            conditionValue: String?,
            textColor: String?,
            backgroundColor: String?,
            bold: Boolean?,
            italic: Boolean?,
            strikethrough: Boolean?,
            priority: Int,
        ): TemplateConditionalFormattingRule =
            TemplateConditionalFormattingRule().apply {
                this.applyTo = applyTo
                this.conditionType = conditionType
                this.conditionValue = conditionValue
                this.textColor = textColor
                this.backgroundColor = backgroundColor
                this.bold = bold
                this.italic = italic
                this.strikethrough = strikethrough
                this.priority = priority
            }
    }
}
