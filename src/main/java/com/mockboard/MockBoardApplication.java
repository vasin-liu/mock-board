package com.mockboard;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * mock-board application entry point.
 *
 * <p>Base package {@code com.mockboard} (D-11). Boots the admin/control plane on
 * {@code server.port} and (from 01-03) reserves a second Tomcat connector on {@code mock.port}
 * for the Phase 2 dispatch plane.
 */
@SpringBootApplication
public class MockBoardApplication {

    public static void main(String[] args) {
        SpringApplication.run(MockBoardApplication.class, args);
    }
}
