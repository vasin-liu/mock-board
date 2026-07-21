package com.mockboard.dispatch;

import jakarta.servlet.ServletRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.RequestFacade;
import org.apache.coyote.AbstractProcessor;
import org.apache.coyote.ActionHook;
import org.apache.tomcat.util.net.NioChannel;
import org.apache.tomcat.util.net.SocketWrapperBase;

import java.io.IOException;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.net.Socket;
import java.nio.channels.SocketChannel;
import java.util.Objects;

/**
 * Tomcat-specific helpers that distinguish graceful FIN close from TCP RST (D-08 / FAULT-05).
 * {@link #closeEstablishedConnection} and {@link #resetConnection} must not share one close path.
 */
public final class TomcatConnectionFaults {

    private static final MethodHandle REQUEST_FACADE_REQUEST;
    private static final MethodHandle COYOTE_REQUEST_HOOK;
    private static final MethodHandle PROCESSOR_GET_SOCKET_WRAPPER;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();

            Field facadeRequest = RequestFacade.class.getDeclaredField("request");
            facadeRequest.setAccessible(true);
            REQUEST_FACADE_REQUEST = lookup.unreflectGetter(facadeRequest);

            Field hookField = org.apache.coyote.Request.class.getDeclaredField("hook");
            hookField.setAccessible(true);
            COYOTE_REQUEST_HOOK = lookup.unreflectGetter(hookField);

            MethodHandles.Lookup processorLookup =
                    MethodHandles.privateLookupIn(AbstractProcessor.class, MethodHandles.lookup());
            PROCESSOR_GET_SOCKET_WRAPPER = processorLookup.findVirtual(
                    AbstractProcessor.class,
                    "getSocketWrapper",
                    java.lang.invoke.MethodType.methodType(SocketWrapperBase.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private TomcatConnectionFaults() {}

    /**
     * Gracefully close the established TCP connection (FIN / client EOF).
     * Does <strong>not</strong> set {@code SO_LINGER(0)}.
     */
    public static void closeEstablishedConnection(HttpServletRequest request) throws IOException {
        Socket socket = resolveSocket(request);
        closeGracefully(socket);
    }

    /**
     * Abort the connection with TCP RST via {@code SO_LINGER(true, 0)} then close.
     */
    public static void resetConnection(HttpServletRequest request) throws IOException {
        Socket socket = resolveSocket(request);
        reset(socket);
    }

    /** Package-visible for unit tests — graceful close path (no linger-0). */
    static void closeGracefully(Socket socket) throws IOException {
        Objects.requireNonNull(socket, "socket");
        socket.close();
    }

    /** Package-visible for unit tests — RST path (linger-0 then close). */
    static void reset(Socket socket) throws IOException {
        Objects.requireNonNull(socket, "socket");
        socket.setSoLinger(true, 0);
        socket.close();
    }

    static Socket resolveSocket(HttpServletRequest request) throws IOException {
        Objects.requireNonNull(request, "request");
        Request catalina = unwrapCatalinaRequest(request);
        org.apache.coyote.Request coyote = catalina.getCoyoteRequest();
        if (coyote == null) {
            throw new IOException("Coyote request unavailable");
        }
        try {
            ActionHook hook = (ActionHook) COYOTE_REQUEST_HOOK.invoke(coyote);
            if (!(hook instanceof AbstractProcessor processor)) {
                throw new IOException("Coyote ActionHook is not an AbstractProcessor: "
                        + (hook == null ? "null" : hook.getClass().getName()));
            }
            SocketWrapperBase<?> wrapper =
                    (SocketWrapperBase<?>) PROCESSOR_GET_SOCKET_WRAPPER.invoke(processor);
            if (wrapper == null) {
                throw new IOException("SocketWrapperBase unavailable on processor");
            }
            Object channel = wrapper.getSocket();
            if (channel instanceof NioChannel nio) {
                SocketChannel io = nio.getIOChannel();
                if (io == null) {
                    throw new IOException("NioChannel has no IO channel");
                }
                return io.socket();
            }
            throw new IOException("Unsupported socket channel type: "
                    + (channel == null ? "null" : channel.getClass().getName()));
        } catch (IOException e) {
            throw e;
        } catch (Throwable t) {
            throw new IOException("Failed to resolve Tomcat socket", t);
        }
    }

    static Request unwrapCatalinaRequest(HttpServletRequest request) throws IOException {
        ServletRequest current = request;
        while (current instanceof jakarta.servlet.ServletRequestWrapper wrapper) {
            current = wrapper.getRequest();
        }
        if (current instanceof Request catalina) {
            return catalina;
        }
        if (current instanceof RequestFacade facade) {
            try {
                return (Request) REQUEST_FACADE_REQUEST.invoke(facade);
            } catch (Throwable t) {
                throw new IOException("Failed to unwrap RequestFacade", t);
            }
        }
        throw new IOException("Not a Catalina request: "
                + (current == null ? "null" : current.getClass().getName()));
    }
}
