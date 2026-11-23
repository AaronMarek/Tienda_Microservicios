package com.tienda.users.test.security;

import com.tienda.users.security.JwtUtil;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class JwtUtilTest {

    private static final String SECRET = "secreto-de-prueba-que-tiene-mas-de-32-bytes";

    private JwtUtil jwtUtil;

    @BeforeEach
    void preparar() {
        jwtUtil = crearJwtUtil(SECRET, 60_000);
    }

    @Test
    void tokenGenerado_esValidoYGuardaEmailYRol() {
        String token = jwtUtil.generarToken("aaron@test.com", "ADMIN");

        Claims claims = jwtUtil.extraerClaims(token);

        assertThat(jwtUtil.isTokenValido(token)).isTrue();
        assertThat(jwtUtil.extraerEmail(token)).isEqualTo("aaron@test.com");
        assertThat(claims.get("rol", String.class)).isEqualTo("ADMIN");
    }

    @Test
    void tokenExpirado_noEsValido() {
        // Expiración negativa: el token nace ya caducado
        JwtUtil caducado = crearJwtUtil(SECRET, -1000);

        String token = caducado.generarToken("aaron@test.com", "USER");

        assertThat(jwtUtil.isTokenValido(token)).isFalse();
    }

    @Test
    void tokenFirmadoConOtraClave_noEsValido() {
        JwtUtil otro = crearJwtUtil("otra-clave-distinta-tambien-de-mas-de-32-bytes", 60_000);

        String token = otro.generarToken("aaron@test.com", "USER");

        assertThat(jwtUtil.isTokenValido(token)).isFalse();
    }

    @Test
    void textoQueNoEsUnToken_noEsValido() {
        assertThat(jwtUtil.isTokenValido("esto-no-es-un-token")).isFalse();
    }

    // No levantamos Spring, así que rellenamos los @Value a mano
    private JwtUtil crearJwtUtil(String secret, long expiration) {
        JwtUtil util = new JwtUtil();
        ReflectionTestUtils.setField(util, "secret", secret);
        ReflectionTestUtils.setField(util, "expiration", expiration);
        return util;
    }
}