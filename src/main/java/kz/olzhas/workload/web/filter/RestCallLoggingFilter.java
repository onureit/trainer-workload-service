package kz.olzhas.workload.web.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class RestCallLoggingFilter extends OncePerRequestFilter {
    private static final Logger LOGGER = LoggerFactory.getLogger(RestCallLoggingFilter.class);
    private static final String API_PREFIX = "/api/";
    private static final int MAX_LOGGED_BODY = 2_000;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(API_PREFIX);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        ContentCachingRequestWrapper cachedRequest =
                new ContentCachingRequestWrapper(request, MAX_LOGGED_BODY);
        ContentCachingResponseWrapper cachedResponse = new ContentCachingResponseWrapper(response);
        String endpoint = endpoint(request);
        long start = System.nanoTime();
        try {
            chain.doFilter(cachedRequest, cachedResponse);
        } finally {
            long durationMs = (System.nanoTime() - start) / 1_000_000;
            LOGGER.info("REST request: {} body={}", endpoint, body(cachedRequest.getContentAsByteArray()));
            logResponse(endpoint, cachedResponse.getStatus(), durationMs,
                    body(cachedResponse.getContentAsByteArray()));
            cachedResponse.copyBodyToResponse();
        }
    }

    private static void logResponse(String endpoint, int status, long durationMs, String body) {
        String message = "REST response: {} status={} durationMs={} body={}";
        if (status >= 500) {
            LOGGER.error(message, endpoint, status, durationMs, body);
        } else if (status >= 400) {
            LOGGER.warn(message, endpoint, status, durationMs, body);
        } else {
            LOGGER.info(message, endpoint, status, durationMs, body);
        }
    }

    private static String endpoint(HttpServletRequest request) {
        String query = request.getQueryString();

        return request.getMethod() + " " + request.getRequestURI() + (query == null ? "" : "?" + query);
    }

    private static String body(byte[] content) {
        if (content.length == 0) {
            return "<empty>";
        }
        String text = new String(content, StandardCharsets.UTF_8);

        return text.length() > MAX_LOGGED_BODY
                ? text.substring(0, MAX_LOGGED_BODY) + "...(truncated)"
                : text;
    }
}
