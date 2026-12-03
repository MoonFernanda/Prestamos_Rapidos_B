package com.proyecto.prestamos.security;

import com.proyecto.prestamos.entity.Usuario;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/** Genera y valida los JSON Web Tokens de la API (RF02, RNF02). */
@Service
public class JwtService {

    private final SecretKey clave;
    private final long expiracionMinutos;

    public JwtService(@Value("${app.jwt.secret}") String secretoBase64,
                      @Value("${app.jwt.expiracion-minutos}") long expiracionMinutos) {
        this.clave = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretoBase64));
        this.expiracionMinutos = expiracionMinutos;
    }

    /** Tipo de token: el de acceso abre la API; el de 2FA solo sirve para verificar el código. */
    public static final String TIPO_ACCESO = "acceso";
    public static final String TIPO_DOS_FACTORES = "2fa";
    private static final long MINUTOS_DESAFIO = 10;

    public String generarToken(Usuario usuario) {
        Instant ahora = Instant.now();
        return Jwts.builder()
                .subject(usuario.getEmail())
                .claim("tipo", TIPO_ACCESO)
                .claim("rol", usuario.getRol().getNombre())
                .claim("nombre", usuario.getNombreCompleto())
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plus(expiracionMinutos, ChronoUnit.MINUTES)))
                .signWith(clave)
                .compact();
    }

    /**
     * Token intermedio: la contraseña fue correcta pero falta el código enviado por correo.
     * No permite usar la API (el filtro JWT lo rechaza); solo sirve en /api/auth/2fa/*.
     */
    public String generarDesafioDosFactores(Usuario usuario) {
        Instant ahora = Instant.now();
        return Jwts.builder()
                .subject(usuario.getEmail())
                .claim("tipo", TIPO_DOS_FACTORES)
                .id(java.util.UUID.randomUUID().toString())
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plus(MINUTOS_DESAFIO, ChronoUnit.MINUTES)))
                .signWith(clave)
                .compact();
    }

    /** Correo de un token de ACCESO. Lanza JwtException si es inválido, expiró o es de otro tipo. */
    public String obtenerUsuario(String token) {
        return sujetoSiEsDelTipo(token, TIPO_ACCESO);
    }

    /** Correo de un token de 2FA pendiente. */
    public String obtenerUsuarioDeDesafio(String token) {
        return sujetoSiEsDelTipo(token, TIPO_DOS_FACTORES);
    }

    private String sujetoSiEsDelTipo(String token, String tipo) {
        var claims = Jwts.parser().verifyWith(clave).build().parseSignedClaims(token).getPayload();
        if (!tipo.equals(claims.get("tipo", String.class))) {
            throw new io.jsonwebtoken.JwtException("Tipo de token no válido para esta operación");
        }
        return claims.getSubject();
    }

    public long getExpiracionSegundos() {
        return expiracionMinutos * 60;
    }
}
