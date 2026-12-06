package com.unev.farmjm.service;

import com.unev.farmjm.model.Categoria;
import com.unev.farmjm.model.Cliente;
import com.unev.farmjm.model.Lote;
import com.unev.farmjm.model.Medicamento;
import com.unev.farmjm.model.Rol;
import com.unev.farmjm.model.Usuario;
import com.unev.farmjm.security.Permisos;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pruebas unitarias de las reglas de negocio de los servicios. Las validaciones ocurren ANTES de tocar la base de datos,
 * por lo que estas pruebas no necesitan MySQL. Módulos: Inventario, Clientes y Usuarios.
 */
class ReglasDeNegocioTest {

    private static Usuario con(String rol) {
        return new Usuario(1, "Test", "Uno", "L-1", "test", "x", new Rol(1, rol, ""), true);
    }

    private static Medicamento medicamentoValido() {
        Medicamento m = new Medicamento();
        m.setCodigo("7460999");
        m.setNombre("Prueba 10mg");
        m.setPrincipioActivo("Prueba");
        m.setPresentacion("Tabletas");
        m.setCategoria(new Categoria(1, "Analgésicos"));
        m.setPrecio(99.50);
        m.setStock(10);
        return m;
    }

    private static Lote loteValido(Medicamento m) {
        return new Lote(0, "L-TEST", m, LocalDate.now().plusDays(200), 10);
    }

    // ------------------------------------------------------------------ Inventario
    /** Partición de equivalencia del precio: cero y negativo son inválidos. */
    @ParameterizedTest(name = "UT-26 Inventario: el precio {0} se rechaza")
    @ValueSource(doubles = {0, -1, -250.75})
    void precioInvalido(double precio) {
        Medicamento m = medicamentoValido();
        m.setPrecio(precio);
        ServicioException e = assertThrows(ServicioException.class,
                () -> new MedicamentoService().guardar(con(Permisos.ADMINISTRADOR), m, loteValido(m)));
        assertEquals("El precio debe ser mayor que cero.", e.getMessage());
    }

    @Test
    @DisplayName("UT-27 Inventario: stock negativo, categoría ausente y controlado sin receta se rechazan")
    void otrasReglasDeInventario() {
        Medicamento stock = medicamentoValido();
        stock.setStock(-1);
        assertEquals("El stock no puede ser negativo.", assertThrows(ServicioException.class,
                () -> new MedicamentoService().guardar(con(Permisos.ADMINISTRADOR), stock, loteValido(stock))).getMessage());

        Medicamento sinCategoria = medicamentoValido();
        sinCategoria.setCategoria(null);
        assertEquals("Seleccione una categoría.", assertThrows(ServicioException.class,
                () -> new MedicamentoService().guardar(con(Permisos.ADMINISTRADOR), sinCategoria, loteValido(sinCategoria))).getMessage());

        Medicamento controlado = medicamentoValido();
        controlado.setControlado(true);
        controlado.setRequiereReceta(false);
        assertEquals("Un medicamento controlado siempre requiere receta.", assertThrows(ServicioException.class,
                () -> new MedicamentoService().guardar(con(Permisos.ADMINISTRADOR), controlado, loteValido(controlado))).getMessage());
    }

    @Test
    @DisplayName("UT-28 Inventario: el Farmacéutico no puede crear ni eliminar medicamentos (permiso en la capa de servicio)")
    void farmaceuticoNoModificaInventario() {
        Medicamento m = medicamentoValido();
        ServicioException crear = assertThrows(ServicioException.class,
                () -> new MedicamentoService().guardar(con(Permisos.FARMACEUTICO), m, loteValido(m)));
        assertTrue(crear.getMessage().contains("no tiene permiso"));
        assertThrows(ServicioException.class, () -> new MedicamentoService().eliminar(con(Permisos.SUPERVISOR), m));
    }

    // ------------------------------------------------------------------ Clientes
    /** Particiones de equivalencia: nombre vacío, documento inválido, teléfono inválido y correo inválido. */
    @ParameterizedTest(name = "UT-29 Clientes: nombre=[{0}] doc=[{1}] tel=[{2}] correo=[{3}] -> {4}")
    @CsvSource(value = {
            "'',            001-0000001-1, 809-555-0111, a@b.com,    'El nombre es obligatorio.'",
            "María Pérez,   abc,           809-555-0111, a@b.com,    'La cédula o RNC solo admite números y guiones (9 a 15 caracteres).'",
            "María Pérez,   001-0000001-1, 12,           a@b.com,    'El teléfono no es válido.'",
            "María Pérez,   001-0000001-1, 809-555-0111, sin-arroba, 'El correo electrónico no es válido.'"
    })
    void clienteInvalido(String nombre, String doc, String tel, String correo, String mensaje) {
        Cliente c = new Cliente(0, nombre, doc, tel, correo);
        ServicioException e = assertThrows(ServicioException.class, () -> new ClienteService().guardar(con(Permisos.FARMACEUTICO), c));
        assertTrue(e.getMessage().contains(mensaje.replace("El nombre es obligatorio.", "El nombre es obligatorio")), e.getMessage());
    }

    @Test
    @DisplayName("UT-30 Clientes: el Farmacéutico no puede eliminar clientes (solo el Administrador)")
    void farmaceuticoNoEliminaClientes() {
        assertThrows(ServicioException.class, () -> new ClienteService().eliminar(con(Permisos.FARMACEUTICO), new Cliente(5, "x", "", "", "")));
        assertThrows(ServicioException.class, () -> new ClienteService().eliminar(con(Permisos.SUPERVISOR), new Cliente(5, "x", "", "", "")));
    }

    // ------------------------------------------------------------------ Usuarios
    private static Usuario nuevoUsuario(String username, String email, Rol rol) {
        Usuario u = new Usuario();
        u.setNombre("Ana");
        u.setApellido("Prueba");
        u.setUsername(username);
        u.setEmail(email);
        u.setRol(rol);
        u.setActivo(true);
        return u;
    }

    @Test
    @DisplayName("UT-31 Usuarios: una contraseña que no cumple la política se rechaza antes de guardar")
    void claveDebil() {
        Usuario nuevo = nuevoUsuario("ana.prueba", "ana@x.com", new Rol(3, "Farmacéutico", ""));
        ServicioException e = assertThrows(ServicioException.class,
                () -> new UsuarioService().crear(con(Permisos.ADMINISTRADOR), nuevo, "corta"));
        assertEquals("La contraseña debe tener al menos 8 caracteres.", e.getMessage());
    }

    /** Particiones del nombre de usuario: con espacio, muy corto, caracteres no permitidos. */
    @ParameterizedTest(name = "UT-32 Usuarios: el usuario [{0}] se rechaza")
    @ValueSource(strings = {"ab", "con espacio", "raro@nombre", "ñandú"})
    void usernameInvalido(String username) {
        Usuario nuevo = nuevoUsuario(username, "", new Rol(3, "Farmacéutico", ""));
        assertThrows(ServicioException.class, () -> new UsuarioService().crear(con(Permisos.ADMINISTRADOR), nuevo, "Clave1234"));
    }

    @Test
    @DisplayName("UT-33 Usuarios: solo el Administrador administra cuentas; el Supervisor recibe un error de permiso")
    void soloAdministradorCreaUsuarios() {
        Usuario nuevo = nuevoUsuario("ana.prueba", "", new Rol(3, "Farmacéutico", ""));
        ServicioException e = assertThrows(ServicioException.class,
                () -> new UsuarioService().crear(con(Permisos.SUPERVISOR), nuevo, "Clave1234"));
        assertTrue(e.getMessage().contains("no tiene permiso"));
    }

    @Test
    @DisplayName("UT-34 Usuarios: el Administrador no puede desactivarse ni quitarse el rol a sí mismo")
    void adminNoSeAutoBloquea() {
        Usuario admin = con(Permisos.ADMINISTRADOR);   // idUsuario = 1
        Usuario desactivado = nuevoUsuario("test", "", new Rol(1, Permisos.ADMINISTRADOR, ""));
        desactivado.setIdUsuario(1);
        desactivado.setActivo(false);
        assertEquals("No puede desactivar su propia cuenta.", assertThrows(ServicioException.class,
                () -> new UsuarioService().actualizar(admin, desactivado, "")).getMessage());

        Usuario sinRol = nuevoUsuario("test", "", new Rol(3, "Farmacéutico", ""));
        sinRol.setIdUsuario(1);
        assertEquals("No puede quitarse a sí mismo el rol de Administrador.", assertThrows(ServicioException.class,
                () -> new UsuarioService().actualizar(admin, sinRol, "")).getMessage());
    }

    @Test
    @DisplayName("UT-35 Usuarios: al actualizar con contraseña débil se rechaza antes de guardar cambios")
    void actualizarClaveDebilSeRechazaAntesDeBd() {
        Usuario admin = con(Permisos.ADMINISTRADOR);
        Usuario otro = nuevoUsuario("otro.user", "", new Rol(3, "Farmacéutico", ""));
        otro.setIdUsuario(99);
        ServicioException e = assertThrows(ServicioException.class,
                () -> new UsuarioService().actualizar(admin, otro, "123"));
        assertEquals("La contraseña debe tener al menos 8 caracteres.", e.getMessage());
    }

    @Test
    @DisplayName("UT-36 Usuarios y Caja: solo Administrador restablece 2FA; Encargado de Inventario no accede a Caja")
    void permisosUsuariosYCajaYReportes() {
        Usuario sup = con(Permisos.SUPERVISOR);
        Usuario objetivo = nuevoUsuario("cajero1", "", new Rol(4, Permisos.CAJERO, ""));
        objetivo.setIdUsuario(4);
        assertThrows(ServicioException.class, () -> new UsuarioService().restablecer2fa(sup, objetivo));

        Usuario inv = con(Permisos.ENCARGADO_INVENTARIO);
        assertThrows(ServicioException.class, () -> new CajaService().cargar(inv));

        ReporteService reportes = new ReporteService();
        assertTrue(reportes.descripcionContenido(con(Permisos.ADMINISTRADOR)).contains("bitácora"));
        assertTrue(reportes.descripcionContenido(inv).contains("Inventario crítico"));
        assertEquals("Sus propias ventas", reportes.descripcionContenido(con(Permisos.CAJERO)));
    }
}
