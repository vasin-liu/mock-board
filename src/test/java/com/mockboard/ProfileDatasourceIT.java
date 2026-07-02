package com.mockboard;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * D-02/DATA-07: Without {@code postgres} profile, the default Spring context binds the H2 driver
 * from {@code application.yml}. Switching to PostgreSQL does not delete {@code ./data/} H2 files
 * (D-06) — developers can return to no-profile H2 development anytime.
 */
@SpringBootTest
class ProfileDatasourceIT {

    @Autowired
    DataSource dataSource;

    @Test
    void defaultProfileUsesH2Datasource() throws SQLException {
        assertThat(dataSource.getConnection().getMetaData().getDatabaseProductName())
                .isEqualToIgnoringCase("H2");
    }
}
