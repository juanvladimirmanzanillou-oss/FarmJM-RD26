package com.unev.farmjm.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Pruebas unitarias de la regla de vencimiento de lotes. Módulo: Inventario. */
class LoteTest {

    @Test
    @DisplayName("UT-19 Lote: vence en 10 días -> 10 días restantes y no está vencido")
    void loteVigente() {
        Lote l = new Lote(1, "L-1", null, LocalDate.now().plusDays(10), 5);
        assertEquals(10, l.getDiasParaVencer());
        assertFalse(l.estaVencido());
    }

    @Test
    @DisplayName("UT-20 Lote: venció ayer -> está vencido; vence hoy (límite) -> 0 días y aún no está vencido")
    void loteVencidoYLimite() {
        assertTrue(new Lote(1, "L-2", null, LocalDate.now().minusDays(1), 5).estaVencido());
        Lote hoy = new Lote(2, "L-3", null, LocalDate.now(), 5);
        assertEquals(0, hoy.getDiasParaVencer());
        assertFalse(hoy.estaVencido());
    }
}
