package org.bisag.metadata.security.jwt;

import static org.springframework.security.web.util.matcher.AntPathRequestMatcher.antMatcher;

import java.util.Arrays;

import org.bisag.metadata.security.filters.AuthHeaderFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import jakarta.servlet.DispatcherType;

@Configuration
public class WebSecurityConfig {

        @Autowired
        private AuthEntryPointJwt jwtEntryPoint;

        @Bean
        AuthTokenFilter authenticationJwtTokenFilter() {
                return new AuthTokenFilter();
        }

        @Bean
        AuthenticationManager authenticationManager(AuthenticationConfiguration config)
                        throws Exception {
                return config.getAuthenticationManager();
        }

        @Bean
        BCryptPasswordEncoder passwordEncoder() {
                return new BCryptPasswordEncoder();
        }

        @Bean
        SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                CorsConfiguration configuration = new CorsConfiguration();
                configuration.setAllowedOrigins(Arrays.asList("*"));
                configuration.setAllowedMethods(Arrays.asList("*"));
                configuration.setAllowedHeaders(Arrays.asList("*"));
                configuration.setExposedHeaders(Arrays.asList("New-Token"));
                UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
                source.registerCorsConfiguration("/**", configuration);

                http
                                .cors(configurer -> configurer.configurationSource(source))
                                .csrf(configurer -> configurer.disable())
                                .sessionManagement(
                                                configurer -> configurer
                                                                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                                .exceptionHandling(
                                                configurer -> configurer.authenticationEntryPoint(jwtEntryPoint))
                                .authorizeHttpRequests(registry -> registry
                                                .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll() // Allow async
                                                // dispatches
                                                .requestMatchers(
                                                                antMatcher("/auth/**"),
                                                                antMatcher("/navigation/**"),
                                                                antMatcher("/search/**"),
                                                                antMatcher("/api/**"),
                                                                antMatcher("/files/**"),
                                                                antMatcher("/register-updated/**"),
                                                                // antMatcher("/gis/**"),
                                                                antMatcher("/ogcapi/**"),
                                                                antMatcher("/error"))
                                                .permitAll()
                                                .anyRequest().authenticated())
                                .addFilterBefore(authenticationJwtTokenFilter(),
                                                UsernamePasswordAuthenticationFilter.class)
                                .addFilterBefore(new AuthHeaderFilter(), AuthTokenFilter.class);

                return http.build();
        }

}
