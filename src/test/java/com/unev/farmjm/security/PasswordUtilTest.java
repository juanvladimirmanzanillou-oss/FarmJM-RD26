package com.unev.farmjm.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/** Pruebas unitarias de contraseñas (BCrypt y política). Módulo: Seguridad / Usuarios. */
class PasswordUtilTest {

    @Test
    @DisplayName("UT-07 BCrypt: el hash nunca es la clave en texto plano y se verifica con la clave correcta")
    void hashYVerificacion() {
        String hash = PasswordUtil.hash("Admin#2026");
        assertNotEquals("Admin#2026", hash);
        assertTrue(hash.startsWith("$2"));
        assertTrue(PasswordUtil.verificar("Admin#2026", hash));
    }

    @Test
    @DisplayName("UT-08 BCrypt: una clave incorrecta, nula o un hash con formato inválido no se aceptan")
    void verificacionInvalida() {
        String hash = PasswordUtil.hash("Admin#2026");
        assertFalse(PasswordUtil.verificar("admin#2026", hash));
        assertFalse(PasswordUtil.verificar(null, hash));
        assertFalse(PasswordUtil.verificar("Admin#2026", "esto-no-es-un-hash"));
    }

    /** Particiones de equivalencia: largo insuficiente, sin números, sin letras y válida. */
    @ParameterizedTest(name = "UT-09 Política de contraseña [{0}]")
    @CsvSource({
            "corta1,       'La contraseña debe tener al menos 8 caracteres.'",
            "soloLetrasAbc, 'La contraseña debe incluir letras y números.'",
            "123456789,     'La contraseña debe incluir letras y números.'",
            "Clave1234,     ",
            "Abcdefg1,      "
    })
    void politica(String clave, String esperado) {
        assertEquals(esperado, PasswordUtil.validarPolitica(clave));
    }

    @Test
    @DisplayName("UT-09b Política: una clave nula se considera inválida")
    void politicaNula() {
        assertEquals("La contraseña debe tener al menos 8 caracteres.", PasswordUtil.validarPolitica(null));
    }
}
