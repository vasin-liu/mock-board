package com.mockboard.admin;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Early Content-Length gate for IMEX/OpenAPI admin POSTs (IMEX WR-02 / OAS WR-03). When
 * {@code Content-Length} is present and exceeds {@link ImexProperties#getMaxBytes()}, rejects
 * before Jackson materializes the body. Missing Content-Length passes through; post-parse checks
 * remain the second line of defense.
 */
@Component
public class ImexPayloadSizeInterceptor implements HandlerInterceptor {

    private final ImexProperties imexProperties;

    public ImexPayloadSizeInterceptor(ImexProperties imexProperties) {
        this.imexProperties = Objects.requireNonNull(imexProperties, "imexProperties");
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler) {
        String contentLength = request.getHeader("Content-Length");
        if (contentLength == null || contentLength.isBlank()) {
            return true;
        }
        long length;
        try {
            length = Long.parseLong(contentLength.trim());
        } catch (NumberFormatException ex) {
            return true;
        }
        long maxBytes = imexProperties.getMaxBytes();
        if (length > maxBytes) {
            throw new ImportValidationException(
                    "Package exceeds max size of " + maxBytes + " bytes",
                    ImportValidationException.CODE_PAYLOAD_TOO_LARGE,
                    List.of(
                            new ImportValidationException.ErrorEntry(
                                    "document",
                                    "payload size "
                                            + length
                                            + " exceeds maxBytes "
                                            + maxBytes)));
        }
        return true;
    }
}
