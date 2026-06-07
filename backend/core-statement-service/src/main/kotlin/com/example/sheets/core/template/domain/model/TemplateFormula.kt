package com.example.sheets.core.template.domain.model

import com.example.sheets.core.common.FormulaScope
import jakarta.persistence.CascadeType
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
import jakarta.persistence.OneToMany
import jakarta.persistence.Table

@Entity
@Table(name = "template_formulas")
class TemplateFormula protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_version_id", nullable = false)
    var templateVersion: StatementTemplateVersion? = null
        protected set

    @Column(name = "target_column_id", nullable = false)
    var targetColumnId: Long = 0
        protected set

    @Column(name = "title")
    var title: String? = null
        protected set

    @Column(name = "expression", nullable = false, columnDefinition = "text")
    var expression: String = ""
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "formula_scope", nullable = false)
    var scope: FormulaScope = FormulaScope.COLUMN
        protected set

    @OneToMany(
        mappedBy = "formula",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    private val _dependencies: MutableList<TemplateFormulaDependency> = mutableListOf()

    val dependencies: List<TemplateFormulaDependency>
        get() = _dependencies.toList()

    internal fun attachTo(version: StatementTemplateVersion) {
        this.templateVersion = version
    }

    fun rename(title: String?) {
        this.title = title?.trim()?.takeIf { it.isNotBlank() }
    }

    fun updateExpression(expression: String) {
        require(expression.isNotBlank()) { "Formula expression must not be blank" }
        this.expression = expression
    }

    fun changeScope(scope: FormulaScope) {
        this.scope = scope
    }

    fun declareDependencies(columnIds: Collection<Long>) {
        _dependencies.clear()
        columnIds.toSet().forEach { columnId ->
            _dependencies.add(TemplateFormulaDependency.create(this, columnId))
        }
    }

    companion object {
        fun create(
            targetColumnId: Long,
            title: String?,
            expression: String,
            scope: FormulaScope,
            dependencies: Collection<Long>,
        ): TemplateFormula {
            require(expression.isNotBlank()) { "Formula expression must not be blank" }
            val formula =
                TemplateFormula().apply {
                    this.targetColumnId = targetColumnId
                    this.title = title?.trim()?.takeIf { it.isNotBlank() }
                    this.expression = expression
                    this.scope = scope
                }
            formula.declareDependencies(dependencies)
            return formula
        }
    }
}
