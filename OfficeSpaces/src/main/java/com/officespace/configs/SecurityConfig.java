package com.officespace.configs;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import static org.springframework.http.HttpMethod.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.officespace.security.JwtAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private JwtAuthenticationFilter jwtAuthFilter;

    @Value("${CORS_ALLOWED_ORIGINS:http://localhost:5173}")
    private String origins;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/", "/index.html", "/assets/**", "/favicon.svg", "/icons.svg", "/images/**").permitAll()
                    .requestMatchers("/test-email", "/notifications/test").denyAll()
                    .requestMatchers(POST, "/register", "/login", "/forgot-password", "/reset-password", "/search/smart").permitAll()
                    .requestMatchers("/users/me", "/users/me/**").authenticated()
                    .requestMatchers(GET, "/users/{id:[0-9]+}").permitAll()
                    .requestMatchers("/users", "/users/**", "/properties/approve/**", "/properties/reject/**").hasRole("ADMIN")
                    .requestMatchers(GET, "/requests/availability").permitAll()
                    .requestMatchers(GET, "/requests").hasRole("ADMIN")
                    .requestMatchers("/requests/status/**", "/requests/owner/**", "/requests/property/**", "/properties/owner/**").hasAnyRole("OWNER", "ADMIN")
                    .requestMatchers(POST, "/notifications").hasRole("ADMIN")
                    .requestMatchers("/payments/**", "/notifications/**", "/requests", "/requests/**").authenticated()
                    .requestMatchers(GET, "/**").permitAll()
                    .requestMatchers("/properties", "/properties/**").hasAnyRole("OWNER", "ADMIN")
                    .anyRequest().authenticated()
            )
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(java.util.Arrays.stream(origins.split(",")).map(String::trim).filter(o -> !o.contains("*")).toList());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "HEAD", "PATCH"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of("*"));
        configuration.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);

        return source;
    }
}