package com.unev.farmjm.integration;

import com.unev.farmjm.model.Caja;
import com.unev.farmjm.model.ComprobanteFiscal;
import com.unev.farmjm.model.DetalleFactura;
import com.unev.farmjm.model.Factura;
import com.unev.farmjm.model.Medicamento;
import com.unev.farmjm.model.Usuario;
import com.unev.farmjm.service.CajaService;
import com.unev.farmjm.service.FacturaService;
import com.unev.farmjm.service.MedicamentoService;
import com.unev.farmjm.service.ServicioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.junit.jupiter.api.Assertions.*;

/** Integración: punto de venta -> servicio de facturas -> transacción en MySQL (factura, detalle, pago y descuento de stock). */
@EnabledIfEnvironmentVariable(named = "FARMJM_IT", matches = "true")
class VentaIT {

    @Test
    @DisplayName("IT-06 Venta: procesar factura -> NCF B02 secuencial, stock descontado en la BD y rechazo por stock insuficiente")
    void ventaConDescuentoDeStock() {
        Usuario farmaceutico = Bd.usuario("jrodriguez");
        FacturaService facturas = new FacturaService();
        Caja caja = new CajaService().cargar(farmaceutico);
        assertTrue(caja.isAbierta(), "el usuario sembrado debe tener la caja abierta");

        Medicamento med = new MedicamentoService().listar(farmaceutico).stream()
                .filter(m -> m.getStock() >= 5 && m.getLoteProximo() != null).findFirst().orElseThrow();
        int stockAntes = med.getStock();
        ComprobanteFiscal tipo = facturas.comprobantes().stream().filter(c -> c.getTipo().equals("B02")).findFirst().orElseThrow();

        Factura f = new Factura();
        f.agregarDetalle(new DetalleFactura(1, med, med.getLoteProximo(), 2, med.getPrecio(), med.getPrecio() * 2));
        int idFactura = 0;
        try {
            f = facturas.procesar(farmaceutico, f, tipo, "Efectivo", caja);
            idFactura = f.getIdFactura();
            assertTrue(f.getNumero().matches("F-\\d{5}"), f.getNumero());
            assertTrue(f.getComprobante().getSecuencia().matches("B02\\d{8}"), f.getComprobante().getSecuencia());

            int stockDespues = new MedicamentoService().listar(farmaceutico).stream()
                    .filter(m -> m.getIdProducto() == med.getIdProducto()).findFirst().orElseThrow().getStock();
            assertEquals(stockAntes - 2, stockDespues, "la venta debe descontar el stock en la base de datos");

            Factura excesiva = new Factura();
            excesiva.agregarDetalle(new DetalleFactura(1, med, med.getLoteProximo(), 99_999, med.getPrecio(), med.getPrecio() * 99_999));
            ServicioException e = assertThrows(ServicioException.class, () -> facturas.procesar(farmaceutico, excesiva, tipo, "Efectivo", caja));
            assertTrue(e.getMessage().contains("Stock insuficiente"));
        } finally {
            if (idFactura > 0) {                       // se revierte la venta para dejar los datos como estaban
                Bd.ejecutar("DELETE FROM pago WHERE id_factura = ?", idFactura);
                Bd.ejecutar("DELETE FROM detalle_factura WHERE id_factura = ?", idFactura);
                Bd.ejecutar("DELETE FROM factura WHERE id_factura = ?", idFactura);
                Bd.ejecutar("UPDATE producto SET stock = stock + 2 WHERE id_producto = ?", med.getIdProducto());
                Bd.ejecutar("UPDATE inventario SET existencia = existencia + 2 WHERE id_producto = ?", med.getIdProducto());
                Bd.ejecutar("UPDATE lote SET cantidad = cantidad + 2 WHERE id_lote = ?", med.getLoteProximo().getIdLote());
                Bd.ejecutar("DELETE FROM log_actividad WHERE accion LIKE ?", "Factura " + f.getNumero() + "%");
            }
        }
    }
}
