package com.unev.farmjm.security;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class TotpSecretProtectorTest {

    private final byte[] clave = new byte[32];

    @Test
    void protegeEnUnFormatoQueCabeEnLaColumnaActualYPuedeDescifrarse() {
        Arrays.fill(clave, (byte) 0x5a);
        String secreto = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP";

        String almacenado = TotpSecretProtector.proteger(secreto, clave, new SecureRandom());

        assertEquals(64, almacenado.length());
        assertTrue(TotpSecretProtector.esProtegido(almacenado));
        assertNotEquals(secreto, almacenado);
        assertEquals(secreto, TotpSecretProtector.revelar(almacenado, clave));
    }

    @Test
    void detectaCambiosEnElSecretoCifrado() {
        Arrays.fill(clave, (byte) 0x2c);
        String almacenado = TotpSecretProtector.proteger(
                "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP", clave, new SecureRandom());
        byte[] sobre = Base64.getUrlDecoder().decode(almacenado);
        sobre[sobre.length - 1] ^= 1;
        String alterado = Base64.getUrlEncoder().withoutPadding().encodeToString(sobre);

        assertThrows(IllegalStateException.class, () -> TotpSecretProtector.revelar(alterado, clave));
    }

    @Test
    void aceptaSecretosHeredadosParaPoderMigrarlos() {
        String antiguo = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP";
        assertFalse(TotpSecretProtector.esProtegido(antiguo));
        assertEquals(antiguo, TotpSecretProtector.revelar(antiguo));
    }
}
