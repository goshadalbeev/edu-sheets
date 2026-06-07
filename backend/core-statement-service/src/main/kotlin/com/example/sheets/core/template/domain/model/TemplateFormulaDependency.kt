package com.example.sheets.core.template.domain.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.io.Serializable

data class TemplateFormulaDependencyPk(
    val formulaId: Long = 0,
    val dependsOnColumnId: Long = 0,
) : Serializable

@Entity
@Table(name = "template_formula_dependencies")
@IdClass(TemplateFormulaDependencyPk::class)
class TemplateFormulaDependency protected constructor() {
    @Id
    @Column(name = "formula_id", nullable = false)
    var formulaId: Long = 0
        protected set

    @Id
    @Column(name = "depends_on_column_id", nullable = false)
    var dependsOnColumnId: Long = 0
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "formula_id", nullable = false, insertable = false, updatable = false)
    var formula: TemplateFormula? = null
        protected set

    companion object {
        internal fun create(
            formula: TemplateFormula,
            dependsOnColumnId: Long,
        ): TemplateFormulaDependency =
            TemplateFormulaDependency().apply {
                this.formula = formula
                this.formulaId = formula.id ?: 0
                this.dependsOnColumnId = dependsOnColumnId
            }
    }
}
