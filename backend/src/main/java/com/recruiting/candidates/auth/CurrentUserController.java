package com.recruiting.candidates.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Lets a client check credentials and find out which actions to offer (e.g. hide "Delete" for viewers). */
@RestController
@Tag(name = "Session")
public class CurrentUserController {

    private static final String ROLE_PREFIX = "ROLE_";

    public record CurrentUser(String username, List<String> roles) {
    }

    @GetMapping("/api/v1/me")
    @Operation(summary = "The authenticated user and their roles")
    public CurrentUser me(Authentication authentication) {
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith(ROLE_PREFIX))
                .map(authority -> authority.substring(ROLE_PREFIX.length()))
                .sorted()
                .toList();
        return new CurrentUser(authentication.getName(), roles);
    }
}
