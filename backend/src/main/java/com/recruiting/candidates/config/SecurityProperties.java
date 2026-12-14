package com.recruiting.candidates.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * API users, bound from {@code app.security.users}. Passwords are supplied through configuration/environment
 * and hashed with BCrypt at startup; they are never stored or logged in plain text.
 */
@Validated
@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(@NotEmpty List<@Valid User> users) {

    public record User(@NotBlank String username, @NotBlank String password, @NotEmpty List<Role> roles) {

        /** Hide the password from accidental logging (records print every field by default). */
        @Override
        public String toString() {
            return "User[username=" + username + ", roles=" + roles + "]";
        }
    }

    /** VIEWER can read and search; RECRUITER can also create, update and delete. */
    public enum Role {
        VIEWER,
        RECRUITER
    }
}
