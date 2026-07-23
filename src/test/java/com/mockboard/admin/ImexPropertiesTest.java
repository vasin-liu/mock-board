package com.mockboard.admin;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * RESEARCH A5: mock.imex.max-bytes defaults to 10 MiB and binds via ImexProperties.
 */
@SpringBootTest
class ImexPropertiesTest {

    @Autowired
    ImexProperties imexProperties;

    @Test
    void defaultsMaxBytesTo10MiB() {
        assertThat(imexProperties.getMaxBytes()).isEqualTo(10_485_760L);
    }
}
