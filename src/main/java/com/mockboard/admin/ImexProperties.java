package com.mockboard.admin;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Operator-tunable IMEX package size bound (RESEARCH A5). Default 10 MiB.
 * Enforcement lives in ImportExportService (11-05/11-06); this class only binds config.
 */
@ConfigurationProperties(prefix = "mock.imex")
public class ImexProperties {

    /** Default: 10 MiB ({@code 10485760}). */
    private long maxBytes = 10_485_760L;

    public long getMaxBytes() {
        return maxBytes;
    }

    public void setMaxBytes(long maxBytes) {
        this.maxBytes = maxBytes;
    }
}
