package com.revente.backend.common;

import org.springframework.security.core.context.SecurityContextHolder;

/** Id of the authenticated user (the JWT subject). */
public final class CurrentUser {

    private CurrentUser() {}

    public static String id() {
        return (String) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }
}
