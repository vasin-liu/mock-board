package com.mockboard.dispatch;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.Socket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Documents D-08 method separation: graceful close vs SO_LINGER(0) RST.
 * Full client EOF vs Connection-reset observability is gated in 10-03 IT.
 */
class TomcatConnectionFaultsTest {

    @Test
    void exposesDistinctCloseAndResetApis() throws Exception {
        Method close = TomcatConnectionFaults.class.getMethod(
                "closeEstablishedConnection", jakarta.servlet.http.HttpServletRequest.class);
        Method reset = TomcatConnectionFaults.class.getMethod(
                "resetConnection", jakarta.servlet.http.HttpServletRequest.class);

        assertThat(Modifier.isStatic(close.getModifiers())).isTrue();
        assertThat(Modifier.isStatic(reset.getModifiers())).isTrue();
        assertThat(close.getName()).isNotEqualTo(reset.getName());
    }

    @Test
    void closeGracefully_doesNotSetSoLinger() throws IOException {
        Socket socket = mock(Socket.class);

        TomcatConnectionFaults.closeGracefully(socket);

        verify(socket, never()).setSoLinger(true, 0);
        verify(socket).close();
    }

    @Test
    void reset_setsSoLingerZeroThenCloses() throws IOException {
        Socket socket = mock(Socket.class);

        TomcatConnectionFaults.reset(socket);

        verify(socket).setSoLinger(true, 0);
        verify(socket).close();
    }

    @Test
    void sourceKeepsCloseAndResetPathsDistinct() {
        // Smoke: both public entry points resolve (static init of MethodHandles must succeed)
        assertThatCode(() -> {
            Class.forName(TomcatConnectionFaults.class.getName());
        }).doesNotThrowAnyException();

        assertThat(TomcatConnectionFaults.class.getDeclaredMethods())
                .extracting(Method::getName)
                .contains("closeEstablishedConnection", "resetConnection", "closeGracefully", "reset");
    }
}
