package com.example.sheets.core.academic.domain.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table

@Entity
@Table(name = "offering_groups")
class OfferingGroupLink protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offering_id", nullable = false)
    var offering: DisciplineOffering? = null
        protected set

    @Column(name = "group_id", nullable = false)
    var groupId: Long = 0
        protected set

    companion object {
        internal fun create(
            offering: DisciplineOffering,
            groupId: Long,
        ): OfferingGroupLink =
            OfferingGroupLink().apply {
                this.offering = offering
                this.groupId = groupId
            }
    }
}
