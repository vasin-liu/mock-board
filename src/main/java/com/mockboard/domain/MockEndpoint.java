package com.mockboard.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.domain.Persistable;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.UUID;

/**
 * Mock configuration aggregate root (D-01/D-02/D-08).
 *
 * <p>Stable, queryable/indexable top-level columns (method/path/priority/enabled) plus audit and
 * optimistic-lock fields; the evolving structure lives in a {@code jsonb} document column mapped
 * to the structured {@link MockConfig} record.
 */
@Entity
@Table(name = "mock_endpoint")
@EntityListeners(AuditingEntityListener.class)
public class MockEndpoint implements Persistable<UUID> {

    @Id
    private UUID id;

    /**
     * When true, Spring Data treats this as a new row even if {@link #id} is pre-assigned
     * (IMEX preserve-ID insert after REPLACE wipe — Pitfall 1). Without this, a non-null id
     * makes {@code save()} call merge and fail for rows that do not exist yet.
     */
    @Transient
    private boolean newForImport;

    @Column(nullable = false)
    private String method;

    @Column(nullable = false)
    private String path;

    @Column(nullable = false)
    private int priority = 5;

    @Column(nullable = false)
    private boolean enabled = true;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "config", columnDefinition = "jsonb", nullable = false)
    private MockConfig config;

    @Version
    private long version;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "updated_by")
    private String updatedBy;

    @Override
    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    @Override
    public boolean isNew() {
        return newForImport || id == null;
    }

    /** Mark as insert for assigned-UUID import writes (avoids merge / optimistic-lock failure). */
    public void markNewForImport() {
        this.newForImport = true;
    }

    /** Clear after load and after persist so in-batch MERGE OVERWRITE does not re-persist (IMEX WR-01). */
    @PostPersist
    @PostLoad
    void clearNewForImport() {
        this.newForImport = false;
    }

    /** Test/package visibility for Persistable lifecycle unit tests. */
    boolean isMarkedNewForImport() {
        return newForImport;
    }

    @PrePersist
    void ensureId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public String getMethod() {
        return method;
    }

    public void setMethod(String method) {
        this.method = method;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public MockConfig getConfig() {
        return config;
    }

    public void setConfig(MockConfig config) {
        this.config = config;
    }

    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }
}
