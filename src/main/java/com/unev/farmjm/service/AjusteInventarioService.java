package com.unev.farmjm.service;

import com.unev.farmjm.dao.AjusteInventarioDAO;
import com.unev.farmjm.model.Medicamento;
import com.unev.farmjm.model.Usuario;
import com.unev.farmjm.security.Accion;
import com.unev.farmjm.security.Modulo;
import com.unev.farmjm.security.Permisos;

import java.sql.SQLException;
import java.time.LocalDate;

/** Validación y autorización de ajustes de inventario. */
public class AjusteInventarioService {
    private final AjusteInventarioDAO dao = new AjusteInventarioDAO();

    public void registrar(Usuario actor, Medicamento medicamento, int cantidad, String motivo,
                          String codigoLote, LocalDate vencimiento) {
        Permisos.exigir(actor, Modulo.INVENTARIO, Accion.EDITAR);
        if (medicamento == null) throw new ServicioException("Seleccione un medicamento.");
        if (cantidad == 0) throw new ServicioException("La cantidad no puede ser cero.");
        if (motivo == null || motivo.isBlank()) throw new ServicioException("Indique el motivo del ajuste.");
        if (cantidad > 0) {
            if (codigoLote == null || codigoLote.isBlank()) throw new ServicioException("Indique el código del nuevo lote.");
            if (vencimiento == null || vencimiento.isBefore(LocalDate.now())) throw new ServicioException("La fecha del lote debe ser vigente.");
        }
        try {
            dao.registrar(actor, medicamento, cantidad, motivo.trim(), codigoLote == null ? null : codigoLote.trim(), vencimiento);
        } catch (SQLException e) {
            if (e.getMessage() != null && (e.getMessage().contains("No hay unidades suficientes")
                    || e.getMessage().contains("Stock insuficiente")))
                throw new ServicioException(e.getMessage());
            throw Errores.bd("ajustar inventario", e);
        }
        Auditoria.registrar(actor, "Inventario", "Ajustó " + (cantidad > 0 ? "+" : "") + cantidad
                + " unidades de " + medicamento.getNombre() + ": " + motivo.trim());
    }
}
