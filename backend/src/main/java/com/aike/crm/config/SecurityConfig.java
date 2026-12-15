package com.aike.crm.config;

import com.aike.crm.security.Roles;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final JsonAuthenticationEntryPoint authenticationEntryPoint;
    private final JsonAccessDeniedHandler accessDeniedHandler;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/auth/login", "/api/health", "/error", "/api/gmail/oauth/callback").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/backups/**").hasRole(Roles.ADMIN)
                        .requestMatchers("/api/users/**").hasRole(Roles.ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/b2b/customers/*/merge").hasRole(Roles.ADMIN)
                        .requestMatchers("/api/gmail/oauth/start", "/api/gmail/mock/connect",
                                "/api/gmail/sync", "/api/gmail/sync-message", "/api/gmail/sync-message/dry-run", "/api/gmail/disconnect", "/api/gmail/sync-logs", "/api/gmail/diagnostics").hasRole(Roles.ADMIN)
                        .requestMatchers(HttpMethod.GET, "/api/gmail/events/*/lead-suggestion").hasRole(Roles.ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/gmail/events/*/link", "/api/gmail/events/*/defer", "/api/gmail/events/*/non-business", "/api/gmail/events/*/create-lead").hasRole(Roles.ADMIN)
                        .requestMatchers("/api/gmail/**").authenticated()
                        .requestMatchers("/api/**").authenticated()
                        .requestMatchers("/auth/**").authenticated()
                        .anyRequest().denyAll())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}

