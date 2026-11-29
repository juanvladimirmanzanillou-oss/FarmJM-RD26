package com.unev.farmjm.integration;

import com.unev.farmjm.model.Cliente;
import com.unev.farmjm.model.Usuario;
import com.unev.farmjm.service.ClienteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Integración: registro -> consulta -> actualización -> eliminación de un cliente (servicio -> DAO -> MySQL). */
@EnabledIfEnvironmentVariable(named = "FARMJM_IT", matches = "true")
class ClienteCrudIT {

    @Test
    @DisplayName("IT-04 Clientes: registrar -> consultar -> actualizar -> eliminar, con permisos por rol")
    void cicloCompletoDeUnCliente() {
        ClienteService servicio = new ClienteService();
        Usuario farmaceutico = Bd.usuario("jrodriguez");
        Usuario admin = Bd.usuario("admin");
        String nombre = "Cliente IT " + (System.nanoTime() % 1_000_000);
        Cliente c = new Cliente(0, nombre, "001-9999999-9", "809-555-9999", "it@prueba.com");
        try {
            servicio.guardar(farmaceutico, c);                                  // registro
            assertTrue(c.getIdCliente() > 0, "la base de datos debe asignar un id");

            assertTrue(buscar(servicio.listar(farmaceutico), nombre), "el cliente registrado debe aparecer en la consulta");

            c.setNombre(nombre + " editado");                                   // actualización
            servicio.guardar(farmaceutico, c);
            assertTrue(buscar(servicio.listar(farmaceutico), nombre + " editado"));

            assertThrows(com.unev.farmjm.service.ServicioException.class, () -> servicio.eliminar(farmaceutico, c),
                    "el Farmacéutico no puede eliminar");
            servicio.eliminar(admin, c);                                        // eliminación lógica
            assertFalse(buscar(servicio.listar(farmaceutico), nombre + " editado"), "ya no debe aparecer en la lista");
        } finally {
            Bd.ejecutar("DELETE FROM log_actividad WHERE accion LIKE ?", "%" + nombre + "%");
            Bd.ejecutar("DELETE FROM cliente WHERE nombre LIKE ?", nombre + "%");
        }
    }

    private static boolean buscar(List<Cliente> lista, String nombre) {
        return lista.stream().anyMatch(x -> x.getNombre().equals(nombre));
    }
}
