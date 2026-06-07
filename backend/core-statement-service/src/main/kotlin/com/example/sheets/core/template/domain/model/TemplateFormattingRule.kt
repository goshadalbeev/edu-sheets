package com.example.sheets.core.template.domain.model

import com.example.sheets.core.common.FormatScope
import com.example.sheets.core.common.HorizontalAlignment
import com.example.sheets.core.common.VerticalAlignment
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
@Table(name = "template_formatting_rules")
class TemplateFormattingRule protected constructor() {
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
    @Column(name = "scope", nullable = false)
    var scope: FormatScope = FormatScope.ALL
        protected set

    @Column(name = "date_format")
    var dateFormat: String? = null
        protected set

    @Column(name = "font_family")
    var fontFamily: String? = null
        protected set

    @Column(name = "font_size")
    var fontSize: Int? = null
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

    @Enumerated(EnumType.STRING)
    @Column(name = "horizontal_align")
    var horizontalAlign: HorizontalAlignment? = null
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "vertical_align")
    var verticalAlign: VerticalAlignment? = null
        protected set

    @Column(name = "wrap_text")
    var wrapText: Boolean? = null
        protected set

    internal fun attachTo(column: TemplateColumn) {
        this.column = column
    }

    companion object {
        @Suppress("LongParameterList")
        fun create(
            scope: FormatScope,
            dateFormat: String?,
            fontFamily: String?,
            fontSize: Int?,
            textColor: String?,
            backgroundColor: String?,
            bold: Boolean?,
            italic: Boolean?,
            horizontalAlign: HorizontalAlignment?,
            verticalAlign: VerticalAlignment?,
            wrapText: Boolean?,
        ): TemplateFormattingRule =
            TemplateFormattingRule().apply {
                this.scope = scope
                this.dateFormat = dateFormat?.trim()?.takeIf { it.isNotBlank() }
                this.fontFamily = fontFamily?.trim()?.takeIf { it.isNotBlank() }
                this.fontSize = fontSize
                this.textColor = textColor?.trim()?.takeIf { it.isNotBlank() }
                this.backgroundColor = backgroundColor?.trim()?.takeIf { it.isNotBlank() }
                this.bold = bold
                this.italic = italic
                this.horizontalAlign = horizontalAlign
                this.verticalAlign = verticalAlign
                this.wrapText = wrapText
            }
    }
}
