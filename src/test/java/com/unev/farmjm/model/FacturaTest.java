package com.unev.farmjm.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/** Pruebas unitarias del cálculo de totales de la factura. Módulo: Punto de Venta. */
class FacturaTest {

    private static Factura conDosLineas() {
        Factura f = new Factura();
        f.agregarDetalle(new DetalleFactura(1, null, null, 2, 250.00, 500.00));   // 2 x Amoxicilina
        f.agregarDetalle(new DetalleFactura(2, null, null, 1, 35.00, 35.00));     // 1 x Paracetamol
        return f;
    }

    @Test
    @DisplayName("UT-15 Factura: sin descuento, subtotal 535.00 + ITBIS 18 % = total 631.30")
    void totalesSinDescuento() {
        Factura f = conDosLineas();
        f.calcularTotales();
        assertEquals(535.00, f.getSubtotal(), 0.001);
        assertEquals(0.0, f.getDescuentoAplicado(), 0.001);
        assertEquals(96.30, f.getItbis(), 0.001);
        assertEquals(631.30, f.getTotal(), 0.001);
    }

    @Test
    @DisplayName("UT-16 Factura: con descuento del 10 % el ITBIS se calcula sobre el monto descontado")
    void totalesConDescuento() {
        Factura f = conDosLineas();
        f.setDescuento(new Descuento(2, "Descuento 10%", 10, true));
        f.calcularTotales();
        assertEquals(53.50, f.getDescuentoAplicado(), 0.001);
        assertEquals(86.67, f.getItbis(), 0.01);
        assertEquals(568.17, f.getTotal(), 0.01);
    }

    @Test
    @DisplayName("UT-17 Factura: una factura sin líneas (caso límite) tiene todos los totales en cero")
    void facturaVacia() {
        Factura f = new Factura();
        f.calcularTotales();
        assertEquals(0.0, f.getSubtotal(), 0.0);
        assertEquals(0.0, f.getItbis(), 0.0);
        assertEquals(0.0, f.getTotal(), 0.0);
    }

    /** Particiones de equivalencia del porcentaje de descuento: 0 %, intermedio, 100 %. */
    @ParameterizedTest(name = "UT-18 Descuento {0} % sobre 1000.00 -> total {1}")
    @CsvSource({"0, 1180.00", "15, 1003.00", "100, 0.00"})
    void particionesDeDescuento(double porcentaje, double totalEsperado) {
        Factura f = new Factura();
        f.agregarDetalle(new DetalleFactura(1, null, null, 1, 1000.00, 1000.00));
        f.setDescuento(new Descuento(1, "d", porcentaje, true));
        f.calcularTotales();
        assertEquals(totalEsperado, f.getTotal(), 0.01);
    }

    @Test
    @DisplayName("CN-02 Factura: descuento superior a 100 % (101 %) se limita a 100 % y no genera total negativo")
    void descuentoMayorACienPorCientoSeLimita() {
        Factura f = new Factura();
        f.agregarDetalle(new DetalleFactura(1, null, null, 1, 1000.00, 1000.00));
        f.setDescuento(new Descuento(1, "101%", 101, true));
        f.calcularTotales();
        assertEquals(1000.00, f.getDescuentoAplicado(), 0.001);
        assertEquals(0.0, f.getItbis(), 0.001);
        assertEquals(0.0, f.getTotal(), 0.001);
    }

    @Test
    @DisplayName("ARS Factura: con cobertura del seguro (800 de 1000), el copago e ITBIS corresponden a la diferencia")
    void calculoConSeguroMedicoArs() {
        Factura f = new Factura();
        f.agregarDetalle(new DetalleFactura(1, null, null, 1, 1000.00, 1000.00));
        f.setCoberturaSeguro(800.00);
        f.calcularTotales();
        assertEquals(1000.00, f.getSubtotal(), 0.001);
        assertEquals(800.00, f.getCoberturaSeguro(), 0.001);
        assertEquals(36.00, f.getItbis(), 0.01);
        assertEquals(236.00, f.getTotal(), 0.01);
        assertEquals(236.00, f.getCopago(), 0.01);
    }
}
