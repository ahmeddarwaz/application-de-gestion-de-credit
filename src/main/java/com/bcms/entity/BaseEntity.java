package com.bcms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.SequenceGenerator;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;

/**
 * Shared superclass for all BCMS entities.
 * Provides id (shared bcms_seq, allocationSize=50), createdAt, updatedAt.
 * Equals/hashCode are id-only to avoid LazyInitializationException on collections.
 * NO @Data — forbidden on JPA entities (see CLAUDE.md).
 */
@MappedSuperclass
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "bcms_seq")
    @SequenceGenerator(name = "bcms_seq", sequenceName = "bcms_seq", allocationSize = 50)
    private Long id;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    /**
     * Id-only equality — safe for use with JPA lazy loading and collections.
     * Two transient (id=null) entities are never equal to each other.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BaseEntity that)) return false;
        return id != null && id.equals(that.id);
    }

    /**
     * Class-based hashCode so that the contract is stable before and after persistence.
     */
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
