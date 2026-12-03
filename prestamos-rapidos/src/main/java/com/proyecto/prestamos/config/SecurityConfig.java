package com.proyecto.prestamos.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.prestamos.dto.ErrorResponse;
import com.proyecto.prestamos.security.JwtAuthenticationFilter;
import com.proyecto.prestamos.security.JwtService;
import com.proyecto.prestamos.security.UsuarioDetailsService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * API REST consumida por el frontend (HTML + JS):
 * - JWT sin sesión (RF02, RNF02)
 * - Autorización por rol con @PreAuthorize en cada endpoint (RF28, RNF03)
 * - CORS para Live Server (RNF14)
 * - Contraseñas con BCrypt (RNF01)
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtService jwtService;
    private final UsuarioDetailsService usuarioDetailsService;
    private final ObjectMapper objectMapper;
    private final List<String> origenesPermitidos;

    public SecurityConfig(JwtService jwtService,
                          UsuarioDetailsService usuarioDetailsService,
                          ObjectMapper objectMapper,
                          @Value("${app.cors.origenes}") List<String> origenesPermitidos) {
        this.jwtService = jwtService;
        this.usuarioDetailsService = usuarioDetailsService;
        this.objectMapper = objectMapper;
        this.origenesPermitidos = origenesPermitidos;
    }

    /**
     * API REST sin estado: JWT, sin sesión y sin CSRF (no usa cookies).
     * El login es en dos pasos (/api/auth/login -> /api/auth/2fa/verificar) y el registro también
     * (/api/auth/registro -> /api/auth/registro/verificar): la cuenta se crea solo con el correo verificado.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(Customizer.withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/api/health", "/api/auth/login",
                        "/api/auth/registro", "/api/auth/registro/verificar", "/api/auth/registro/reenviar",
                        "/api/auth/clave/olvido", "/api/auth/clave/restablecer", "/api/auth/2fa/verificar", "/api/auth/2fa/reenviar", "/api/auth/dni/*", "/api/catalogos/**", "/error").permitAll()
                .anyRequest().authenticated())
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, e) ->
                        escribirError(res, HttpStatus.UNAUTHORIZED,
                                "Debe iniciar sesión o su token expiró", "NO_AUTENTICADO"))
                .accessDeniedHandler((req, res, e) ->
                        escribirError(res, HttpStatus.FORBIDDEN,
                                "No tiene permisos para esta operación", "ACCESO_DENEGADO")))
            .addFilterBefore(new JwtAuthenticationFilter(jwtService, usuarioDetailsService),
                    UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origenesPermitidos);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        // Permite al frontend leer el nombre del archivo al ver un documento adjunto
        config.setExposedHeaders(List.of("Content-Disposition"));
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    /** RNF01: hash BCrypt con 10 rondas. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    private void escribirError(HttpServletResponse res, HttpStatus status, String mensaje, String codigo)
            throws IOException {
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(res.getWriter(), ErrorResponse.de(mensaje, codigo));
    }
}
