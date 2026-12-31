package com.hiip.datastorage.config;

import com.hiip.datastorage.security.AuthenticationRateLimitFilter;
import com.hiip.datastorage.security.JwtAuthenticationEntryPoint;
import com.hiip.datastorage.security.JwtAuthenticationFilter;
import com.hiip.datastorage.security.UserRole;
import com.hiip.datastorage.service.authentication.CustomUserDetailsService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.cors.CorsConfigurationSource;
import jakarta.servlet.DispatcherType;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;

    @Autowired
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Autowired
    private CorsConfigurationSource corsConfigurationSource;

    @Value("${app.rate-limit.enabled:false}")
    private boolean rateLimitEnabled;

    @Value("${hiip.security.auth-rate-limit-attempts:10}")
    private int authRateLimitAttempts;

    @Value("${hiip.security.auth-rate-limit-window-ms:60000}")
    private long authRateLimitWindowMs;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource))
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(PathPatternRequestMatcher.withDefaults().matcher("/api/v1/auth/login")).permitAll()
                .requestMatchers(PathPatternRequestMatcher.withDefaults().matcher("/api/v1/auth/refresh")).permitAll()
                .requestMatchers(PathPatternRequestMatcher.withDefaults().matcher("/api/v1/auth/logout")).authenticated()
                .requestMatchers(PathPatternRequestMatcher.withDefaults().matcher("/actuator/health")).permitAll()
                .requestMatchers(PathPatternRequestMatcher.withDefaults().matcher("/actuator/info")).permitAll()
                .requestMatchers(PathPatternRequestMatcher.withDefaults().matcher("/swagger-ui/**")).permitAll()
                .requestMatchers(PathPatternRequestMatcher.withDefaults().matcher("/v3/api-docs/**")).permitAll()
                .requestMatchers(PathPatternRequestMatcher.withDefaults().matcher("/swagger-ui.html")).permitAll()
                .requestMatchers(PathPatternRequestMatcher.withDefaults().matcher("/")).permitAll()
                .requestMatchers(PathPatternRequestMatcher.withDefaults().matcher("/ui")).permitAll()
                .requestMatchers(PathPatternRequestMatcher.withDefaults().matcher("/ui/**")).permitAll()
                .requestMatchers(PathPatternRequestMatcher.withDefaults().matcher("/api/v1/users/**")).hasRole(UserRole.ADMIN.getRoleName())
                .requestMatchers(PathPatternRequestMatcher.withDefaults().matcher("/api/v1/data/**")).authenticated()
                .requestMatchers(PathPatternRequestMatcher.withDefaults().matcher("/api/v1/categories/**")).authenticated()
                .anyRequest().denyAll()
            )
            .exceptionHandling(ex -> ex.authenticationEntryPoint(jwtAuthenticationEntryPoint))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
            .userDetailsService(customUserDetailsService);

        // Add rate limit filter before JWT processing
        if (rateLimitEnabled) {
            http.addFilterBefore(new AuthenticationRateLimitFilter(authRateLimitAttempts, authRateLimitWindowMs),
                    UsernamePasswordAuthenticationFilter.class);
        }
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
