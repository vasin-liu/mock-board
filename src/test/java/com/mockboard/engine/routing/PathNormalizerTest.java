package com.mockboard.engine.routing;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PathNormalizerTest {

    @Test
    void normalizesLeadingSlashAndTrailingSlash() {
        assertThat(PathNormalizer.normalize("/orders")).isEqualTo("/orders");
        assertThat(PathNormalizer.normalize("/orders/")).isEqualTo("/orders");
        assertThat(PathNormalizer.normalize("orders")).isEqualTo("/orders");
    }

    @Test
    void preservesRootAndBlankInputs() {
        assertThat(PathNormalizer.normalize("/")).isEqualTo("/");
        assertThat(PathNormalizer.normalize("")).isEqualTo("/");
        assertThat(PathNormalizer.normalize(null)).isEqualTo("/");
    }

    @Test
    void isCaseSensitive() {
        assertThat(PathNormalizer.normalize("/Orders")).isEqualTo("/Orders");
    }
}
