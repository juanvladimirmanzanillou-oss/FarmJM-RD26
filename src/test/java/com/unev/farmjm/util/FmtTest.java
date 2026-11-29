package com.unev.farmjm.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Pruebas unitarias del formato de dinero y fechas. Módulo: Utilidades / Reportes. */
class FmtTest {

    @Test
    @DisplayName("UT-24 Formato: 1234.5 se muestra como RD$ 1,234.50")
    void dineroNormal() {
        assertEquals("RD$ 1,234.50", Fmt.dinero(1234.5));
    }

    @Test
    @DisplayName("UT-25 Formato: cero (límite) se muestra como RD$ 0.00 y una fecha nula como guion")
    void casosLimite() {
        assertEquals("RD$ 0.00", Fmt.dinero(0));
        assertEquals("-", Fmt.fecha(null));
        assertEquals("17/10/2026", Fmt.fecha(LocalDate.of(2026, 10, 17)));
    }
}
