package com.unev.farmjm;

import com.unev.farmjm.dao.RolDAO;
import com.unev.farmjm.dao.UsuarioDAO;
import com.unev.farmjm.db.ConexionBD;
import com.unev.farmjm.model.Rol;
import com.unev.farmjm.model.Usuario;
import com.unev.farmjm.security.PasswordUtil;
import com.unev.farmjm.security.Permisos;
import com.unev.farmjm.security.TotpSecretProtector;
import com.unev.farmjm.service.ServicioException;

import java.io.Console;
import java.sql.SQLException;
import java.util.Scanner;

/**
 * Utilidad de consola para crear la primera cuenta Administrador en una base recién instalada,
 * sin incluir contraseñas ni hashes en el código ni en los scripts SQL.
 * <p>
 * Uso interactivo: {@code java -cp target/farmjm-2.0.jar com.unev.farmjm.CrearAdmin}
 * O mediante variables de entorno: {@code FARMJM_ADMIN_USER}, {@code FARMJM_ADMIN_PASSWORD},
 * {@code FARMJM_ADMIN_NOMBRE}, {@code FARMJM_ADMIN_APELLIDO}, {@code FARMJM_ADMIN_EMAIL}.
 */
public final class CrearAdmin {

    private static Scanner stdin;

    private CrearAdmin() { }

    public static void main(String[] args) {
        try {
            ejecutar();
        } catch (ServicioException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        } catch (SQLException e) {
            System.err.println("Error de base de datos: " + e.getMessage());
            System.exit(1);
        } finally {
            ConexionBD.cerrar();
        }
    }

    private static void ejecutar() throws SQLException {
        UsuarioDAO usuarioDao = new UsuarioDAO();
        if (usuarioDao.contarAdministradoresActivosExcluyendo(0) > 0) {
            throw new ServicioException("Ya existe al menos un Administrador activo en la base de datos.");
        }

        Rol adminRol = new RolDAO().listar().stream()
                .filter(r -> Permisos.ADMINISTRADOR.equals(r.getNombre()))
                .findFirst()
                .orElseThrow(() -> new ServicioException(
                        "No existe el rol Administrador en la tabla rol. Ejecute primero sql/farmjm.sql o sql/farmjm_nube.sql."));

        String username = leer("FARMJM_ADMIN_USER", "Usuario administrador (ej. admin): ");
        String nombre = leer("FARMJM_ADMIN_NOMBRE", "Nombre: ");
        String apellido = leer("FARMJM_ADMIN_APELLIDO", "Apellido: ");
        String email = leerOpcional("FARMJM_ADMIN_EMAIL", "Correo electrónico (opcional): ");
        String clave = leerClave();

        if (!username.matches("[A-Za-z0-9._-]{3,40}")) {
            throw new ServicioException("El usuario debe tener 3 a 40 caracteres (letras, números, punto, guion).");
        }
        if (nombre.isBlank() || apellido.isBlank()) {
            throw new ServicioException("Nombre y apellido son obligatorios.");
        }
        if (!email.isBlank() && !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new ServicioException("El correo electrónico no es válido.");
        }
        String errClave = PasswordUtil.validarPolitica(clave);
        if (errClave != null) throw new ServicioException(errClave);
        if (usuarioDao.buscarPorUsername(username) != null) {
            throw new ServicioException("El usuario \"" + username + "\" ya existe.");
        }

        Usuario admin = new Usuario();
        admin.setUsername(username);
        admin.setNombre(nombre);
        admin.setApellido(apellido);
        admin.setEmail(email.isBlank() ? null : email);
        admin.setActivo(true);
        admin.setRol(adminRol);

        usuarioDao.insertar(admin, PasswordUtil.hash(clave));
        System.out.println("Administrador creado correctamente: " + admin.getUsername()
                + " (id " + admin.getIdUsuario() + "). Active su 2FA en el primer inicio de sesión.");
        if (!TotpSecretProtector.configurada()) {
            System.out.println("Aviso: configure security.totp.encryption.key en config.properties "
                    + "(o FARMJM_SECURITY_TOTP_ENCRYPTION_KEY) antes de iniciar sesión y activar el 2FA.");
        }
    }

    private static Scanner scanner() {
        if (stdin == null) stdin = new Scanner(System.in);
        return stdin;
    }

    private static String leer(String env, String prompt) {
        String v = System.getenv(env);
        if (v != null && !v.isBlank()) return v.trim();
        Console c = System.console();
        if (c != null) {
            String line = c.readLine(prompt);
            return line == null ? "" : line.trim();
        }
        System.out.print(prompt);
        return scanner().hasNextLine() ? scanner().nextLine().trim() : "";
    }

    private static String leerOpcional(String env, String prompt) {
        String v = System.getenv(env);
        if (v != null) return v.trim();
        Console c = System.console();
        if (c != null) {
            String line = c.readLine(prompt);
            return line == null ? "" : line.trim();
        }
        System.out.print(prompt);
        return scanner().hasNextLine() ? scanner().nextLine().trim() : "";
    }

    private static String leerClave() {
        String v = System.getenv("FARMJM_ADMIN_PASSWORD");
        if (v != null && !v.isEmpty()) return v;
        Console c = System.console();
        if (c != null) {
            char[] pass = c.readPassword("Contraseña (mínimo 8 caracteres, letras y números): ");
            if (pass == null) return "";
            String s = new String(pass);
            java.util.Arrays.fill(pass, '\0');
            return s;
        }
        System.out.print("Contraseña (mínimo 8 caracteres, letras y números): ");
        return scanner().hasNextLine() ? scanner().nextLine() : "";
    }
}
