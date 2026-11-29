package com.unev.farmjm.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/** Pruebas unitarias del segundo factor (TOTP, RFC 6238). Módulo: Seguridad / 2FA. */
class TotpTest {

    /** Clave de prueba del estándar RFC 6238 (ASCII "12345678901234567890" en Base32). */
    private static final String SECRETO_RFC = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    @Test
    @DisplayName("UT-01 TOTP: el código para t=59 s coincide con el vector de la RFC 6238 (287082)")
    void codigoVectorRfcT59() {
        assertEquals("287082", Totp.codigo(SECRETO_RFC, 59_000L));
    }

    @Test
    @DisplayName("UT-02 TOTP: el código para t=1111111109 s coincide con el vector de la RFC 6238 (081804)")
    void codigoVectorRfcT1111111109() {
        assertEquals("081804", Totp.codigo(SECRETO_RFC, 1_111_111_109_000L));
    }

    @Test
    @DisplayName("UT-03 TOTP: un secreto nuevo tiene 32 caracteres Base32 y acepta su código actual")
    void secretoNuevoYVerificacion() {
        String secreto = Totp.nuevoSecreto();
        assertEquals(32, secreto.length());
        assertTrue(secreto.matches("[A-Z2-7]{32}"));
        assertTrue(Totp.verificar(secreto, Totp.codigo(secreto, System.currentTimeMillis())));
    }

    @ParameterizedTest(name = "UT-04 TOTP: se rechaza el código con formato inválido [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {"12345", "1234567", "abcdef", "12 456", "-12345"})
    void rechazaFormatoInvalido(String codigo) {
        assertFalse(Totp.verificar(SECRETO_RFC, codigo));
    }

    @Test
    @DisplayName("UT-05 TOTP: Base32 codifica y decodifica sin pérdida")
    void base32IdaYVuelta() {
        byte[] datos = {0, 1, 2, 3, (byte) 250, (byte) 255, 42, 7, 99, 100};
        assertArrayEquals(datos, Totp.decodificarBase32(Totp.base32(datos)));
    }

    @Test
    @DisplayName("UT-06 TOTP: la URI del QR incluye emisor, usuario, clave y parámetros")
    void uriDelQr() {
        String uri = Totp.uri("FarmJM", "admin", SECRETO_RFC);
        assertTrue(uri.startsWith("otpauth://totp/FarmJM:admin?"));
        assertTrue(uri.contains("secret=" + SECRETO_RFC));
        assertTrue(uri.contains("digits=6") && uri.contains("period=30"));
    }
}
