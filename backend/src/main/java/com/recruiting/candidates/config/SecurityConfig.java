package com.recruiting.candidates.config;

import com.recruiting.candidates.candidate.api.CandidateController;
import com.recruiting.candidates.common.error.ErrorCode;
import com.recruiting.candidates.common.error.GlobalExceptionHandler;
import com.recruiting.candidates.common.error.ProblemDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.firewall.RequestRejectedHandler;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;

/**
 * Stateless HTTP Basic authentication with role-based access:
 * <ul>
 *   <li>{@code GET} candidate endpoints: VIEWER or RECRUITER</li>
 *   <li>{@code POST/PUT/DELETE} candidate endpoints: RECRUITER only</li>
 *   <li>Health check and API docs: public</li>
 * </ul>
 * CSRF protection is disabled because the API uses no cookies or sessions: every request carries
 * its own credentials, so a browser cannot be tricked into sending them.
 */
@Configuration
public class SecurityConfig {

    private static final String CANDIDATES = CandidateController.BASE_PATH + "/**";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            AuthenticationEntryPoint authenticationEntryPoint,
                                            AccessDeniedHandler accessDeniedHandler) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(basic -> basic.authenticationEntryPoint(authenticationEntryPoint))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, CANDIDATES).hasAnyRole(Roles.VIEWER, Roles.RECRUITER)
                        .requestMatchers(CANDIDATES).hasRole(Roles.RECRUITER)
                        .anyRequest().authenticated())
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        // Delegating encoder: BCrypt by default, and stored hashes carry their algorithm id for future upgrades.
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(SecurityProperties properties, PasswordEncoder encoder) {
        return new InMemoryUserDetailsManager(properties.users().stream()
                .map(user -> User.withUsername(user.username())
                        .password(encoder.encode(user.password()))
                        .roles(user.roles().stream().map(Enum::name).toArray(String[]::new))
                        .build())
                .toList());
    }

    /** 401 in the same problem+json format as every other error, without a browser login pop-up. */
    @Bean
    AuthenticationEntryPoint authenticationEntryPoint(ObjectMapper objectMapper) {
        return (request, response, ex) -> writeProblem(request, response, objectMapper, ProblemDetails.create(
                HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, "Authentication is required to access this resource"));
    }

    @Bean
    AccessDeniedHandler accessDeniedHandler(ObjectMapper objectMapper) {
        return (request, response, ex) -> writeProblem(request, response, objectMapper, ProblemDetails.create(
                HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, "You do not have permission to perform this action"));
    }

    /**
     * 400 instead of a 500 when the firewall rejects a request before it reaches a controller
     * (e.g. a newline in a header or an encoded slash in the URL). Picked up by the security filter chain.
     */
    @Bean
    RequestRejectedHandler requestRejectedHandler(ObjectMapper objectMapper) {
        return (request, response, ex) -> writeProblem(request, response, objectMapper, ProblemDetails.create(
                HttpStatus.BAD_REQUEST, ErrorCode.BAD_REQUEST, GlobalExceptionHandler.REQUEST_REJECTED_DETAIL));
    }

    private static void writeProblem(HttpServletRequest request,
                                     HttpServletResponse response,
                                     ObjectMapper objectMapper,
                                     ProblemDetail problem)
            throws IOException {
        problem.setInstance(URI.create(request.getRequestURI()));
        response.setStatus(problem.getStatus());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }

    /** Role names as plain strings for the request matchers. */
    private static final class Roles {
        static final String VIEWER = SecurityProperties.Role.VIEWER.name();
        static final String RECRUITER = SecurityProperties.Role.RECRUITER.name();
    }
}
