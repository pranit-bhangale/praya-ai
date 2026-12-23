package com.pranit.praya.security.internal.config;

import com.pranit.praya.shared.security.PublicEndpointProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Default in-memory, session-based Spring Security configuration.
 * Credentials and CORS are strictly configured via {@code application.yaml} under {@code praya.security}.
 * Endpoints contributed by {@link PublicEndpointProvider} beans are public;
 * all other endpoints require authentication.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfiguration {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(SecurityProperties properties, PasswordEncoder passwordEncoder) {
        final SecurityProperties.UserProperties userProps = properties.user();
        final UserDetails user = User.builder()
                .username(userProps.username())
                .password(passwordEncoder.encode(userProps.password()))
                .roles(userProps.roles().toArray(String[]::new))
                .build();
        return new InMemoryUserDetailsManager(user);
    }

    @Bean
    public PublicEndpointProvider defaultPublicEndpoints() {
        return () -> new String[]{
                "/actuator/health",
                "/actuator/health/**",
                "/login",
                "/login.html",
                "/logout",
                "/logout.html",
                "/auth.css",
                "/api/chat/prompts"
        };
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(final SecurityProperties properties) {
        final SecurityProperties.CorsProperties corsProps = properties.cors();
        final CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(corsProps.allowedOrigins());
        config.setAllowedMethods(corsProps.allowedMethods());
        config.setAllowedHeaders(corsProps.allowedHeaders());
        config.setAllowCredentials(corsProps.allowCredentials());
        config.setMaxAge(corsProps.maxAge());
        final UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            final HttpSecurity http,
            final CorsConfigurationSource corsConfigurationSource,
            final List<PublicEndpointProvider> publicEndpointProviders
    ) {
        final String[] publicPaths = publicEndpointProviders.stream()
                .flatMap(provider -> Arrays.stream(provider.publicEndpoints()))
                .distinct()
                .toArray(String[]::new);

        return http
                .cors(cors -> cors
                        .configurationSource(corsConfigurationSource))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .defaultSuccessUrl("/", false)
                        .failureUrl("/login?error")
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll())
                .httpBasic(Customizer.withDefaults())
                .authorizeHttpRequests(auth -> {
                    if (publicPaths.length > 0) auth.requestMatchers(publicPaths).permitAll();
                    auth.anyRequest().authenticated();
                })
                .build();
    }
}
