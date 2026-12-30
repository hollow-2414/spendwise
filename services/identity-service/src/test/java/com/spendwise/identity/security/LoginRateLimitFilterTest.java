package com.spendwise.identity.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class LoginRateLimitFilterTest {

    private LoginRateLimitFilter filter;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private FilterChain filterChain;

    @BeforeEach
    void setUp() {
        filter = new LoginRateLimitFilter();

        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        filterChain = mock(FilterChain.class);

        when(request.getRequestURI())
                .thenReturn("/api/v1/auth/login");

        when(request.getMethod())
                .thenReturn("POST");

        when(request.getRemoteAddr())
                .thenReturn("127.0.0.1");
    }

    @Test
    void shouldAllowFirstFiveLoginAttempts()
            throws ServletException, IOException {

        StringWriter responseBody = new StringWriter();

        when(response.getWriter())
                .thenReturn(new PrintWriter(responseBody));

        for (int i = 0; i < 5; i++) {
            filter.doFilterInternal(
                    request,
                    response,
                    filterChain
            );
        }

        verify(filterChain, times(5))
                .doFilter(request, response);

        verify(response, never())
                .setStatus(HttpStatus.TOO_MANY_REQUESTS.value());    }

    @Test
    void shouldRejectSixthLoginAttempt()
            throws ServletException, IOException {

        StringWriter responseBody = new StringWriter();

        when(response.getWriter())
                .thenReturn(new PrintWriter(responseBody));

        for (int i = 0; i < 6; i++) {
            filter.doFilterInternal(
                    request,
                    response,
                    filterChain
            );
        }

        verify(filterChain, times(5))
                .doFilter(request, response);

        verify(response)
                .setStatus(HttpStatus.TOO_MANY_REQUESTS.value());

        assertTrue(responseBody.toString()
                .contains("Too many login attempts"));
    }

    @Test
    void shouldAllowRequestsOtherThanLogin()
            throws ServletException, IOException {

        when(request.getRequestURI())
                .thenReturn("/api/v1/auth/register");

        filter.doFilterInternal(
                request,
                response,
                filterChain
        );

        verify(filterChain)
                .doFilter(request, response);

        verify(response, never())
                .setStatus(HttpStatus.TOO_MANY_REQUESTS.value());    }
}
