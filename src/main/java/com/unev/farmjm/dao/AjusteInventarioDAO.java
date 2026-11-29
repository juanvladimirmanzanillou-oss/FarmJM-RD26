package com.unev.farmjm.dao;

import com.unev.farmjm.db.ConexionBD;
import com.unev.farmjm.model.Medicamento;
import com.unev.farmjm.model.Usuario;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

/** Ajustes de existencias en una transacción, con movimiento de lotes FEFO y bitácora. */
public class AjusteInventarioDAO {
    public void registrar(Usuario actor, Medicamento medicamento, int cantidad, String motivo,
                          String codigoLote, LocalDate vencimiento) throws SQLException {
        try (Connection con = ConexionBD.getConexion()) {
            con.setAutoCommit(false);
            try {
                int stock;
                try (PreparedStatement ps = con.prepareStatement(
                        "SELECT stock FROM producto WHERE id_producto=? AND activo=1 FOR UPDATE")) {
                    ps.setInt(1, medicamento.getIdProducto());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new SQLException("El medicamento ya no está activo.");
                        stock = rs.getInt(1);
                    }
                }
                if (cantidad < 0) descontarLotes(con, medicamento.getIdProducto(), -cantidad);
                else if (cantidad > 0) {
                    try (PreparedStatement ps = con.prepareStatement(
                            "INSERT INTO lote(id_producto,codigo_lote,fecha_vencimiento,cantidad) VALUES(?,?,?,?)")) {
                        ps.setInt(1, medicamento.getIdProducto());
                        ps.setString(2, codigoLote);
                        ps.setDate(3, java.sql.Date.valueOf(vencimiento));
                        ps.setInt(4, cantidad);
                        ps.executeUpdate();
                    }
                } else throw new SQLException("La cantidad del ajuste no puede ser cero.");
                if (stock + cantidad < 0) throw new SQLException("Stock insuficiente para el ajuste solicitado.");

                try (PreparedStatement ps = con.prepareStatement("UPDATE producto SET stock=? WHERE id_producto=?")) {
                    ps.setInt(1, stock + cantidad);
                    ps.setInt(2, medicamento.getIdProducto());
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE inventario SET existencia=?,ultima_actualizacion=NOW() WHERE id_producto=?")) {
                    ps.setInt(1, stock + cantidad);
                    ps.setInt(2, medicamento.getIdProducto());
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO ajuste_inventario(id_producto,cantidad,motivo,fecha,id_usuario) VALUES(?,?,?,NOW(),?)")) {
                    ps.setInt(1, medicamento.getIdProducto());
                    ps.setInt(2, cantidad);
                    ps.setString(3, motivo);
                    ps.setInt(4, actor.getIdUsuario());
                    ps.executeUpdate();
                }
                con.commit();
            } catch (SQLException | RuntimeException ex) {
                con.rollback();
                throw ex;
            }
        }
    }

    private void descontarLotes(Connection con, int idProducto, int cantidad) throws SQLException {
        int restante = cantidad;
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT id_lote,cantidad FROM lote WHERE id_producto=? AND cantidad>0 ORDER BY fecha_vencimiento,id_lote FOR UPDATE")) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next() && restante > 0) {
                    int descontar = Math.min(restante, rs.getInt("cantidad"));
                    try (PreparedStatement upd = con.prepareStatement("UPDATE lote SET cantidad=cantidad-? WHERE id_lote=?")) {
                        upd.setInt(1, descontar);
                        upd.setInt(2, rs.getInt("id_lote"));
                        upd.executeUpdate();
                    }
                    restante -= descontar;
                }
            }
        }
        if (restante > 0) throw new SQLException("No hay unidades suficientes registradas en los lotes.");
    }
}
