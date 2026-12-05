package com.moneyfesting.backend.security;

import org.springframework.security.core.Authentication;

import com.moneyfesting.backend.exception.ApiException;

/** Reads the logged-in user's id that JwtAuthenticationFilter stored on the request. */
public final class CurrentUser {

    private CurrentUser() {}

    public static Long id(Authentication authentication) {
        if (authentication != null && authentication.getDetails() instanceof Long id) {
            return id;
        }
        throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "Please log in again");
    }
}
