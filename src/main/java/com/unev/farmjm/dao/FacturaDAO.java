package com.unev.farmjm.dao;

import com.unev.farmjm.db.ConexionBD;
import com.unev.farmjm.model.*;

import java.sql.*;
import java.time.LocalDate;
import java.util.Map;

/** Guarda una venta completa (factura, detalle, pago y descuento de stock) en una sola transacción. */
public class FacturaDAO {
    private static volatile boolean columnasArsVerificadas;

    public void guardar(Factura f, String metodoPago) throws SQLException {
        guardar(f, Map.of(metodoPago, f.getTotal()));
    }

    public void guardar(Factura f, Map<String, Double> pagos) throws SQLException {
        try (Connection con = ConexionBD.getConexion()) {
            asegurarColumnasArs(con);
            con.setAutoCommit(false);
            try {
                String tipo = f.getComprobante().getTipo();
                String ncf = siguienteNcf(con, tipo);

                String sql = "INSERT INTO factura (numero, ncf, fecha, subtotal, descuento_aplicado, itbis, total, " +
                             "id_cliente, id_usuario, id_caja, id_comprobante, id_descuento, ars, no_afiliado, no_autorizacion, cobertura_seguro, copago) " +
                             "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
                try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, "TMP" + (System.nanoTime() % 1_000_000_000L));
                    ps.setString(2, ncf);
                    ps.setTimestamp(3, Timestamp.valueOf(f.getFecha()));
                    ps.setDouble(4, redondear(f.getSubtotal()));
                    ps.setDouble(5, redondear(f.getDescuentoAplicado()));
                    ps.setDouble(6, redondear(f.getItbis()));
                    ps.setDouble(7, redondear(f.getTotal()));
                    if (f.getCliente() == null) ps.setNull(8, Types.INTEGER); else ps.setInt(8, f.getCliente().getIdCliente());
                    ps.setInt(9, f.getUsuario().getIdUsuario());
                    ps.setInt(10, f.getCaja().getIdCaja());
                    ps.setInt(11, f.getComprobante().getIdComprobante());
                    if (f.getDescuento() == null) ps.setNull(12, Types.INTEGER); else ps.setInt(12, f.getDescuento().getIdDescuento());
                    ps.setString(13, f.getArs());
                    ps.setString(14, f.getNoAfiliado());
                    ps.setString(15, f.getNoAutorizacion());
                    ps.setDouble(16, redondear(f.getCoberturaSeguro()));
                    ps.setDouble(17, redondear(f.getCopago()));
                    ps.executeUpdate();
                    try (ResultSet k = ps.getGeneratedKeys()) {
                        k.next();
                        f.setIdFactura(k.getInt(1));
                    }
                }
                f.setNumero(String.format("F-%05d", f.getIdFactura()));
                try (PreparedStatement ps = con.prepareStatement("UPDATE factura SET numero = ? WHERE id_factura = ?")) {
                    ps.setString(1, f.getNumero());
                    ps.setInt(2, f.getIdFactura());
                    ps.executeUpdate();
                }

                for (DetalleFactura d : f.getDetalles()) {
                    try (PreparedStatement ps = con.prepareStatement(
                            "UPDATE producto SET stock = stock - ? WHERE id_producto = ? AND stock >= ?")) {
                        ps.setInt(1, d.getCantidad());
                        ps.setInt(2, d.getProducto().getIdProducto());
                        ps.setInt(3, d.getCantidad());
                        if (ps.executeUpdate() == 0) {
                            throw new SQLException("Stock insuficiente de " + d.getProducto().getNombre());
                        }
                    }
                    descontarLotesFefo(con, f.getIdFactura(), d);
                    try (PreparedStatement ps = con.prepareStatement(
                            "UPDATE inventario SET existencia = GREATEST(existencia - ?, 0), ultima_actualizacion = NOW() WHERE id_producto = ?")) {
                        ps.setInt(1, d.getCantidad());
                        ps.setInt(2, d.getProducto().getIdProducto());
                        ps.executeUpdate();
                    }
                }

                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO pago (id_factura, metodo, monto, fecha) VALUES (?,?,?,?)")) {
                    for (Map.Entry<String, Double> pago : pagos.entrySet()) {
                        if (pago.getValue() <= 0) continue;
                        ps.setInt(1, f.getIdFactura());
                        ps.setString(2, pago.getKey());
                        ps.setDouble(3, redondear(pago.getValue()));
                        ps.setTimestamp(4, Timestamp.valueOf(f.getFecha()));
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                f.setComprobante(new ComprobanteFiscal(f.getComprobante().getIdComprobante(), tipo,
                        f.getComprobante().getDescripcion(), ncf));
                con.commit();
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        }
    }

    /** Safe additive upgrade for Render databases created before ARS billing was available. */
    private static synchronized void asegurarColumnasArs(Connection con) throws SQLException {
        if (columnasArsVerificadas) return;
        String[][] columnas = {
                {"ars", "VARCHAR(80) NULL"}, {"no_afiliado", "VARCHAR(80) NULL"},
                {"no_autorizacion", "VARCHAR(80) NULL"}, {"cobertura_seguro", "DECIMAL(10,2) NOT NULL DEFAULT 0"},
                {"copago", "DECIMAL(10,2) NOT NULL DEFAULT 0"}
        };
        DatabaseMetaData md = con.getMetaData();
        for (String[] columna : columnas) {
            boolean existe = false;
            try (ResultSet rs = md.getColumns(con.getCatalog(), null, "factura", columna[0])) {
                existe = rs.next();
            }
            if (!existe) {
                try (Statement st = con.createStatement()) {
                    st.executeUpdate("ALTER TABLE factura ADD COLUMN " + columna[0] + " " + columna[1]);
                }
            }
        }
        columnasArsVerificadas = true;
    }

    /** Reserva y descuenta primero los lotes vigentes con vencimiento más próximo (FEFO). */
    private void descontarLotesFefo(Connection con, int facturaId, DetalleFactura detalle) throws SQLException {
        String sql = "SELECT id_lote, codigo_lote, fecha_vencimiento, cantidad FROM lote "
                + "WHERE id_producto = ? AND cantidad > 0 AND fecha_vencimiento >= ? "
                + "ORDER BY fecha_vencimiento, id_lote FOR UPDATE";
        int pendiente = detalle.getCantidad();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, detalle.getProducto().getIdProducto());
            ps.setDate(2, Date.valueOf(LocalDate.now()));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next() && pendiente > 0) {
                    int disponible = rs.getInt("cantidad");
                    int tomar = Math.min(disponible, pendiente);
                    int loteId = rs.getInt("id_lote");
                    try (PreparedStatement upd = con.prepareStatement(
                            "UPDATE lote SET cantidad = cantidad - ? WHERE id_lote = ? AND cantidad >= ? AND fecha_vencimiento >= ?")) {
                        upd.setInt(1, tomar);
                        upd.setInt(2, loteId);
                        upd.setInt(3, tomar);
                        upd.setDate(4, Date.valueOf(LocalDate.now()));
                        if (upd.executeUpdate() != 1) throw new SQLException("El lote cambió durante la venta; vuelva a intentar.");
                    }
                    double subtotal = redondear(tomar * detalle.getPrecioUnitario());
                    try (PreparedStatement ins = con.prepareStatement(
                            "INSERT INTO detalle_factura (id_factura, id_producto, id_lote, cantidad, precio_unitario, subtotal) VALUES (?,?,?,?,?,?)")) {
                        ins.setInt(1, facturaId);
                        ins.setInt(2, detalle.getProducto().getIdProducto());
                        ins.setInt(3, loteId);
                        ins.setInt(4, tomar);
                        ins.setDouble(5, detalle.getPrecioUnitario());
                        ins.setDouble(6, subtotal);
                        ins.executeUpdate();
                    }
                    pendiente -= tomar;
                }
            }
        }
        if (pendiente > 0) {
            throw new SQLException("No hay existencias vigentes suficientes de " + detalle.getProducto().getNombre()
                    + ". Los lotes vencidos no se pueden vender.");
        }
    }

    /** Siguiente NCF del tipo dado, por ejemplo B0200000001, calculado desde la base de datos. */
    private String siguienteNcf(Connection con, String tipo) throws SQLException {
        String sql = "SELECT COALESCE(MAX(CAST(SUBSTRING(ncf, ?) AS UNSIGNED)), 0) + 1 FROM factura WHERE ncf LIKE ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tipo.length() + 1);
            ps.setString(2, tipo + "%");
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return String.format("%s%08d", tipo, rs.getInt(1));
            }
        }
    }

    private double redondear(double v) { return Math.round(v * 100.0) / 100.0; }
}
