package com.unev.farmjm.service;

import com.unev.farmjm.dao.CatalogoDAO;
import com.unev.farmjm.dao.CompraDAO;
import com.unev.farmjm.model.Lote;
import com.unev.farmjm.model.Medicamento;
import com.unev.farmjm.model.OrdenCompra;
import com.unev.farmjm.model.Proveedor;
import com.unev.farmjm.model.Usuario;
import com.unev.farmjm.security.Accion;
import com.unev.farmjm.security.Modulo;
import com.unev.farmjm.security.Permisos;
import com.unev.farmjm.util.Fmt;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Reglas de negocio de recepción de compras y actualización de inventario. */
public class CompraService {
    private final CompraDAO dao = new CompraDAO();
    private final CatalogoDAO catalogo = new CatalogoDAO();

    public List<Proveedor> proveedores(Usuario actor) {
        Permisos.exigir(actor, Modulo.COMPRAS, Accion.VER);
        try { return catalogo.proveedores(); }
        catch (SQLException e) { throw Errores.bd("listar proveedores", e); }
    }

    public List<OrdenCompra> recientes(Usuario actor) {
        Permisos.exigir(actor, Modulo.COMPRAS, Accion.VER);
        try { return dao.recientes(); }
        catch (SQLException e) { throw Errores.bd("listar compras", e); }
    }

    public Proveedor crearProveedor(Usuario actor, Proveedor proveedor) {
        Permisos.exigir(actor, Modulo.COMPRAS, Accion.CREAR);
        if (proveedor == null || proveedor.getNombre() == null || proveedor.getNombre().isBlank())
            throw new ServicioException("El nombre del proveedor es obligatorio.");
        try { catalogo.crearProveedor(proveedor); }
        catch (SQLException e) { throw Errores.bd("crear proveedor", e); }
        Auditoria.registrar(actor, "Proveedores", "Registró al proveedor " + proveedor.getNombre().trim());
        return proveedor;
    }

    public void recibir(Usuario actor, Proveedor proveedor, Medicamento medicamento, int cantidad,
                        double costo, String codigoLote, LocalDate vencimiento) {
        Permisos.exigir(actor, Modulo.COMPRAS, Accion.CREAR);
        if (proveedor == null || medicamento == null) throw new ServicioException("Seleccione proveedor y medicamento.");
        if (cantidad <= 0) throw new ServicioException("La cantidad recibida debe ser mayor que cero.");
        if (!Double.isFinite(costo) || costo <= 0) throw new ServicioException("El costo unitario debe ser mayor que cero.");
        if (codigoLote == null || codigoLote.isBlank()) throw new ServicioException("El código del lote es obligatorio.");
        if (vencimiento == null || vencimiento.isBefore(LocalDate.now())) throw new ServicioException("No se aceptan lotes vencidos.");
        Lote lote = new Lote(0, codigoLote.trim(), medicamento, vencimiento, cantidad);
        try { dao.registrar(actor, proveedor, medicamento, cantidad, costo, lote); }
        catch (SQLException e) { throw Errores.bd("registrar compra", e); }
        Auditoria.registrar(actor, "Compras", "Recibió " + cantidad + " unidades de " + medicamento.getNombre()
                + " del proveedor " + proveedor.getNombre() + " por " + Fmt.dinero(cantidad * costo)
                + " (lote " + codigoLote.trim() + ")");
    }
}
