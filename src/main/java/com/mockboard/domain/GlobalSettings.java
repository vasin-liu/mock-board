package com.mockboard.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import jakarta.persistence.EntityListeners;

import java.time.Instant;

/**
 * Singleton global fallback settings row (D-27/D-28).
 */
@Entity
@Table(name = "global_settings")
@EntityListeners(AuditingEntityListener.class)
public class GlobalSettings {

    @Id
    private Long id = 1L;

    @Column(name = "fallback_status")
    private Integer fallbackStatus;

    @Column(name = "fallback_body", columnDefinition = "TEXT")
    private String fallbackBody;

    @Column(name = "fallback_content_type", length = 128)
    private String fallbackContentType;

    @Version
    private long version;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getFallbackStatus() {
        return fallbackStatus;
    }

    public void setFallbackStatus(Integer fallbackStatus) {
        this.fallbackStatus = fallbackStatus;
    }

    public String getFallbackBody() {
        return fallbackBody;
    }

    public void setFallbackBody(String fallbackBody) {
        this.fallbackBody = fallbackBody;
    }

    public String getFallbackContentType() {
        return fallbackContentType;
    }

    public void setFallbackContentType(String fallbackContentType) {
        this.fallbackContentType = fallbackContentType;
    }

    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
