package com.bhashavoice.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Rejects oversized bodies before Jackson reads them. 2,000 chars of Indic text is ~6 KB UTF-8; 32 KB is generous. */
@Component
public class RequestSizeFilter extends OncePerRequestFilter {
    static final long MAX_BODY_BYTES = 32 * 1024;

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if (req.getContentLengthLong() > MAX_BODY_BYTES) {
            res.setStatus(413);
            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
            res.getWriter().write("{\"code\":\"PAYLOAD_TOO_LARGE\",\"message\":\"Request body is too large.\"}");
            return;
        }
        chain.doFilter(req, res);
    }
}
