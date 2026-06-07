package com.example.sheets.core.template.domain.model

import com.example.sheets.core.common.ColumnKind
import com.example.sheets.core.common.DataType
import com.example.sheets.core.common.GradingMethod
import com.example.sheets.core.common.json.MapJsonConverter
import jakarta.persistence.CascadeType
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
import jakarta.persistence.OneToMany
import jakarta.persistence.OneToOne
import jakarta.persistence.Table
import org.hibernate.annotations.Fetch
import org.hibernate.annotations.FetchMode

@Entity
@Table(name = "template_columns")
class TemplateColumn protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_sheet_id", nullable = false)
    var sheet: TemplateSheet? = null
        protected set

    @Column(name = "column_key", nullable = false)
    var columnKey: String = ""
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "column_kind", nullable = false)
    var columnKind: ColumnKind = ColumnKind.CONTROL
        protected set

    @Column(name = "title", nullable = false)
    var title: String = ""
        protected set

    @Column(name = "order_num", nullable = false)
    var orderNum: Int = 0
        protected set

    @Column(name = "width")
    var width: Int? = null
        protected set

    @Column(name = "editable", nullable = false)
    var editable: Boolean = false
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "data_type")
    var dataType: DataType? = null
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "grading_method")
    var gradingMethod: GradingMethod? = null
        protected set

    @Column(name = "source_ref")
    var sourceRef: String? = null
        protected set

    @Column(name = "config_json", columnDefinition = "text")
    @Convert(converter = MapJsonConverter::class)
    var config: Map<String, Any?>? = null
        protected set

    @OneToOne(
        mappedBy = "column",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    var validationRule: TemplateValidationRule? = null
        internal set

    @OneToMany(
        mappedBy = "column",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    @Fetch(FetchMode.SUBSELECT)
    private val _formattingRules: MutableList<TemplateFormattingRule> = mutableListOf()

    @OneToMany(
        mappedBy = "column",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    @Fetch(FetchMode.SUBSELECT)
    private val _conditionalFormattingRules: MutableList<TemplateConditionalFormattingRule> = mutableListOf()

    val formattingRules: List<TemplateFormattingRule>
        get() = _formattingRules.toList()

    val conditionalFormattingRules: List<TemplateConditionalFormattingRule>
        get() = _conditionalFormattingRules.toList()

    internal fun attachTo(sheet: TemplateSheet) {
        this.sheet = sheet
    }

    internal fun reassignKey(newKey: String) {
        require(newKey.isNotBlank()) { "Column key must not be blank" }
        this.columnKey = newKey.trim()
    }

    fun rename(newTitle: String) {
        require(newTitle.isNotBlank()) { "Column title must not be blank" }
        this.title = newTitle.trim()
    }

    fun reorder(newOrder: Int) {
        this.orderNum = newOrder
    }

    fun updateWidth(newWidth: Int?) {
        this.width = newWidth?.takeIf { it > 0 }
    }

    fun changeEditable(editable: Boolean) {
        require(columnKind != ColumnKind.INDICATOR && columnKind != ColumnKind.SYSTEM) {
            "Column of kind=$columnKind cannot be made editable — it is always read-only"
        }
        this.editable = editable
    }

    fun changeGradingMethod(method: GradingMethod?) {
        this.gradingMethod = method
    }

    fun changeDataType(newType: DataType?) {
        this.dataType = newType
    }

    fun updateConfig(config: Map<String, Any?>?) {
        this.config = config
    }

    fun replaceValidationRule(rule: TemplateValidationRule?) {
        rule?.attachTo(this)
        this.validationRule = rule
    }

    fun addFormattingRule(rule: TemplateFormattingRule) {
        rule.attachTo(this)
        _formattingRules.add(rule)
    }

    fun removeFormattingRule(rule: TemplateFormattingRule) {
        _formattingRules.remove(rule)
    }

    fun addConditionalFormattingRule(rule: TemplateConditionalFormattingRule) {
        rule.attachTo(this)
        _conditionalFormattingRules.add(rule)
    }

    fun removeConditionalFormattingRule(rule: TemplateConditionalFormattingRule) {
        _conditionalFormattingRules.remove(rule)
    }

    fun forceResetFormattingRules() {
        _formattingRules.clear()
    }

    fun forceResetConditionalFormattingRules() {
        _conditionalFormattingRules.clear()
    }

    companion object {
        @Suppress("LongParameterList")
        fun create(
            columnKey: String,
            columnKind: ColumnKind,
            title: String,
            orderNum: Int,
            width: Int?,
            editable: Boolean,
            dataType: DataType?,
            gradingMethod: GradingMethod?,
            sourceRef: String?,
            config: Map<String, Any?>?,
        ): TemplateColumn {
            require(columnKey.isNotBlank()) { "Column key must not be blank" }
            require(title.isNotBlank()) { "Column title must not be blank" }
            val effectiveEditable =
                when (columnKind) {
                    ColumnKind.INDICATOR, ColumnKind.SYSTEM -> false
                    else -> editable
                }
            return TemplateColumn().apply {
                this.columnKey = columnKey.trim()
                this.columnKind = columnKind
                this.title = title.trim()
                this.orderNum = orderNum
                this.width = width?.takeIf { it > 0 }
                this.editable = effectiveEditable
                this.dataType = dataType
                this.gradingMethod = gradingMethod
                this.sourceRef = sourceRef?.trim()?.takeIf { it.isNotBlank() }
                this.config = config
            }
        }
    }
}
