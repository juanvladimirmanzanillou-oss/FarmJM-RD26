package com.unev.farmjm.integration;

import com.unev.farmjm.model.Categoria;
import com.unev.farmjm.model.Lote;
import com.unev.farmjm.model.Medicamento;
import com.unev.farmjm.model.Usuario;
import com.unev.farmjm.service.MedicamentoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Integración: crear -> listar -> editar -> eliminar un medicamento (servicio -> DAO -> producto, medicamento, lote, inventario). */
@EnabledIfEnvironmentVariable(named = "FARMJM_IT", matches = "true")
class InventarioIT {

    @Test
    @DisplayName("IT-05 Inventario: crear medicamento con lote -> aparece en la lista -> editar precio -> eliminar (lógico)")
    void cicloCompletoDeUnMedicamento() {
        MedicamentoService servicio = new MedicamentoService();
        Usuario supervisor = Bd.usuario("supervisor");
        Usuario admin = Bd.usuario("admin");
        Categoria categoria = servicio.categorias().get(0);
        String codigo = "IT" + (System.nanoTime() % 10_000_000);

        Medicamento m = new Medicamento();
        m.setCodigo(codigo);
        m.setNombre("Medicamento IT");
        m.setPrincipioActivo("Prueba");
        m.setPresentacion("Tabletas");
        m.setCategoria(categoria);
        m.setPrecio(100.00);
        m.setStock(15);
        try {
            servicio.guardar(supervisor, m, new Lote(0, "L-IT", m, LocalDate.now().plusDays(300), 15));
            assertTrue(m.getIdProducto() > 0);

            Medicamento leido = buscar(servicio, supervisor, codigo);
            assertNotNull(leido, "el medicamento creado debe aparecer en el inventario");
            assertEquals(15, leido.getStock());
            assertNotNull(leido.getLoteProximo());

            leido.setPrecio(125.50);
            servicio.guardar(supervisor, leido, leido.getLoteProximo());
            assertEquals(125.50, buscar(servicio, supervisor, codigo).getPrecio(), 0.001);

            assertThrows(com.unev.farmjm.service.ServicioException.class, () -> servicio.eliminar(supervisor, leido),
                    "el Supervisor no puede eliminar");
            servicio.eliminar(admin, leido);
            assertNull(buscar(servicio, supervisor, codigo), "tras eliminar ya no debe aparecer");
        } finally {
            int id = m.getIdProducto();
            if (id > 0) {
                Bd.ejecutar("DELETE FROM lote WHERE id_producto = ?", id);
                Bd.ejecutar("DELETE FROM inventario WHERE id_producto = ?", id);
                Bd.ejecutar("DELETE FROM medicamento WHERE id_producto = ?", id);
                Bd.ejecutar("DELETE FROM producto WHERE id_producto = ?", id);
            }
            Bd.ejecutar("DELETE FROM log_actividad WHERE accion LIKE ?", "%" + codigo + "%");
        }
    }

    private static Medicamento buscar(MedicamentoService s, Usuario u, String codigo) {
        return s.listar(u).stream().filter(x -> x.getCodigo().equals(codigo)).findFirst().orElse(null);
    }
}
