package com.unev.farmjm.dao;

import com.unev.farmjm.db.ConexionBD;
import com.unev.farmjm.model.Lote;
import com.unev.farmjm.model.Medicamento;
import com.unev.farmjm.model.OrdenCompra;
import com.unev.farmjm.model.Proveedor;
import com.unev.farmjm.model.Usuario;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Registro transaccional de compras recibidas y sus existencias por lote. */
public class CompraDAO {
    public void registrar(Usuario actor, Proveedor proveedor, Medicamento medicamento, int cantidad,
                          double costo, Lote lote) throws SQLException {
        try (Connection con = ConexionBD.getConexion()) {
            con.setAutoCommit(false);
            try {
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO orden_compra(id_proveedor,fecha,estado,total) VALUES(?,?,'Recibida',?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, proveedor.getIdProveedor());
                    ps.setDate(2, Date.valueOf(LocalDate.now()));
                    ps.setDouble(3, cantidad * costo);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("No se obtuvo el número de compra.");
                    }
                }
                int idOrden;
                try (Statement st = con.createStatement(); ResultSet rs = st.executeQuery("SELECT LAST_INSERT_ID()")) {
                    rs.next(); idOrden = rs.getInt(1);
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO detalle_orden_compra(id_orden,id_producto,cantidad,costo_unitario) VALUES(?,?,?,?)")) {
                    ps.setInt(1, idOrden); ps.setInt(2, medicamento.getIdProducto());
                    ps.setInt(3, cantidad); ps.setDouble(4, costo); ps.executeUpdate();
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO lote(codigo_lote,fecha_vencimiento,cantidad,id_producto) VALUES(?,?,?,?)")) {
                    ps.setString(1, lote.getCodigoLote()); ps.setDate(2, Date.valueOf(lote.getFechaVencimiento()));
                    ps.setInt(3, cantidad); ps.setInt(4, medicamento.getIdProducto()); ps.executeUpdate();
                }
                try (PreparedStatement ps = con.prepareStatement("UPDATE producto SET stock=stock+? WHERE id_producto=? AND activo=1")) {
                    ps.setInt(1, cantidad); ps.setInt(2, medicamento.getIdProducto());
                    if (ps.executeUpdate() != 1) throw new SQLException("El medicamento ya no está disponible.");
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE inventario SET existencia=existencia+?,ultima_actualizacion=NOW() WHERE id_producto=?")) {
                    ps.setInt(1, cantidad); ps.setInt(2, medicamento.getIdProducto());
                    if (ps.executeUpdate() != 1) throw new SQLException("No se encontró el registro de inventario.");
                }
                con.commit();
            } catch (SQLException | RuntimeException e) {
                con.rollback(); throw e;
            }
        }
    }

    public List<OrdenCompra> recientes() throws SQLException {
        List<OrdenCompra> lista = new ArrayList<>();
        String sql = "SELECT o.id_orden,o.fecha,o.estado,o.total,p.id_proveedor,p.nombre "
                + "FROM orden_compra o JOIN proveedor p ON p.id_proveedor=o.id_proveedor ORDER BY o.id_orden DESC LIMIT 200";
        try (Connection con = ConexionBD.getConexion(); PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Proveedor p = new Proveedor(rs.getInt("id_proveedor"), rs.getString("nombre"), null, null, null);
                lista.add(new OrdenCompra(rs.getInt("id_orden"), p, rs.getDate("fecha").toLocalDate(),
                        rs.getString("estado"), rs.getDouble("total")));
            }
        }
        return lista;
    }
}
