package com.unev.farmjm.dao;

import com.unev.farmjm.db.ConexionBD;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Consultas para los reportes PDF. */
public class ReporteDAO {

    public record VentaFila(String numero, String ncf, LocalDateTime fecha, String usuario,
                            double subtotal, double descuento, double itbis, double total, String metodo) { }

    public record InventarioFila(String codigo, String nombre, int stock, String lote, LocalDate vence) { }
    public record ProductoVentaFila(String codigo, String medicamento, String usuario, int unidades, double total) { }

    public List<ProductoVentaFila> productosVendidos(LocalDate desde, LocalDate hasta, Integer idUsuario) throws SQLException {
        String sql = "SELECT p.codigo, p.nombre, u.username, SUM(df.cantidad), SUM(df.subtotal) " +
                "FROM detalle_factura df JOIN factura f ON f.id_factura=df.id_factura " +
                "JOIN producto p ON p.id_producto=df.id_producto JOIN usuario u ON u.id_usuario=f.id_usuario " +
                "WHERE DATE(f.fecha) BETWEEN ? AND ? " + (idUsuario == null ? "" : "AND f.id_usuario=? ") +
                "GROUP BY p.codigo,p.nombre,u.username ORDER BY p.nombre,u.username";
        List<ProductoVentaFila> filas = new ArrayList<>();
        try (Connection con = ConexionBD.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(desde)); ps.setDate(2, Date.valueOf(hasta));
            if (idUsuario != null) ps.setInt(3, idUsuario);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) filas.add(new ProductoVentaFila(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getDouble(5)));
            }
        }
        return filas;
    }

    /** Ventas entre dos fechas (inclusive). Si idUsuario no es null solo trae las de ese usuario. */
    public List<VentaFila> ventas(LocalDate desde, LocalDate hasta, Integer idUsuario) throws SQLException {
        String sql = "SELECT f.numero, f.ncf, f.fecha, u.username, f.subtotal, f.descuento_aplicado, f.itbis, f.total, " +
                "COALESCE((SELECT GROUP_CONCAT(p.metodo) FROM pago p WHERE p.id_factura = f.id_factura), '-') AS metodo " +
                "FROM factura f JOIN usuario u ON u.id_usuario = f.id_usuario " +
                "WHERE DATE(f.fecha) BETWEEN ? AND ? " + (idUsuario == null ? "" : "AND f.id_usuario = ? ") +
                "ORDER BY f.fecha";
        List<VentaFila> l = new ArrayList<>();
        try (Connection con = ConexionBD.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(desde));
            ps.setDate(2, Date.valueOf(hasta));
            if (idUsuario != null) ps.setInt(3, idUsuario);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    l.add(new VentaFila(rs.getString(1), rs.getString(2), rs.getTimestamp(3).toLocalDateTime(),
                            rs.getString(4), rs.getDouble(5), rs.getDouble(6), rs.getDouble(7), rs.getDouble(8), rs.getString(9)));
                }
            }
        }
        return l;
    }

    /** Medicamentos con stock bajo (≤ 10) o con el lote más próximo vencido o por vencer (≤ 90 días). */
    public List<InventarioFila> inventarioCritico() throws SQLException {
        String sql = "SELECT p.codigo, p.nombre, p.stock, l.codigo_lote, l.fecha_vencimiento FROM producto p " +
                "JOIN medicamento m ON m.id_producto = p.id_producto " +
                "LEFT JOIN (" +
                "  SELECT l1.id_producto, l1.id_lote, l1.codigo_lote, l1.fecha_vencimiento " +
                "  FROM lote l1 " +
                "  JOIN (SELECT id_producto, MIN(fecha_vencimiento) AS fecha_min FROM lote GROUP BY id_producto) fmin " +
                "    ON fmin.id_producto = l1.id_producto AND fmin.fecha_min = l1.fecha_vencimiento " +
                "  JOIN (SELECT id_producto, fecha_vencimiento, MIN(id_lote) AS lote_min FROM lote GROUP BY id_producto, fecha_vencimiento) lmin " +
                "    ON lmin.id_producto = l1.id_producto AND lmin.fecha_vencimiento = l1.fecha_vencimiento AND lmin.lote_min = l1.id_lote " +
                ") l ON l.id_producto = p.id_producto " +
                "WHERE p.activo = 1 AND (p.stock <= 10 OR l.fecha_vencimiento <= DATE_ADD(CURDATE(), INTERVAL 90 DAY)) " +
                "ORDER BY l.fecha_vencimiento, p.nombre";
        List<InventarioFila> l = new ArrayList<>();
        try (Connection con = ConexionBD.getConexion(); PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Date v = rs.getDate(5);
                l.add(new InventarioFila(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getString(4),
                        v == null ? null : v.toLocalDate()));
            }
        }
        return l;
    }
}
