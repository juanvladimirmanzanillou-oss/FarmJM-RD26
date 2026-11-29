# Informe de revisión de seguridad de FarmJM

**Fecha:** 21/11/2026  
**Alcance:** revisión estática de código Java, dependencias directas, configuración, API web, scripts SQL y archivos de ejemplo. No se conectó ni se modificó ninguna base de datos remota.

## Hallazgos corregidos

1. **OpenJFX desactualizado.** El proyecto usaba 21.0.2. Se actualizó a OpenJFX 21.0.13.1, último parche publicado para la línea 21 al momento de esta revisión; la versión 21.0.13 incorpora correcciones de seguridad y 21.0.13.1 contiene una corrección adicional. Referencias: [notas oficiales de OpenJFX 21](https://gluonhq.com/products/javafx/openjfx-21-release-notes/) y [CPU de OpenJFX de octubre de 2026](https://gluonhq.com/news/2026-10-20-oct-2026-critical-patch-update/).
2. **Semillas TOTP en texto claro.** Ahora se almacenan con AES-256-GCM y una clave externa a MySQL. El formato cifrado cabe en el `VARCHAR(64)` actual; no requiere cambio de esquema. Las semillas antiguas en Base32 siguen funcionando temporalmente y se cifran tras un inicio 2FA correcto cuando la clave ya está configurada.
3. **Credenciales reales en la plantilla de ejemplo.** `config.example.properties` ahora contiene marcadores, incluida la clave 2FA. La configuración privada `config.properties` no forma parte del ZIP.
4. **Contraseña MySQL fija y privilegios amplios en el script local.** Se sustituyó la contraseña predecible por un marcador obligatorio y el usuario de aplicación recibe solo `SELECT`, `INSERT`, `UPDATE` y `DELETE`. Se añadió `sql/rotar_usuario_local.sql` para rotar el usuario existente sin borrar datos.
5. **API web expuesta por HTTP en todas las interfaces.** El servidor ahora escucha por defecto en `127.0.0.1`; `FARMJM_WEB_HOST` permite la interfaz interna de Render detrás de su terminación TLS. También se limita el cuerpo JSON a 1 MB para reducir consumo abusivo de recursos.
6. **Exposición innecesaria de hashes y secretos al listar usuarios.** La consulta de administración ya no solicita `clave_hash` ni `totp_secret`; solo la búsqueda interna de autenticación carga esos campos.

## Controles revisados

- Las operaciones DAO observadas usan `PreparedStatement`; no encontré concatenación de entradas de usuario dentro de consultas SQL.
- La autenticación usa BCrypt, bloqueo de intentos fallidos y TOTP; los tokens web son aleatorios, expiran y se guardan en `sessionStorage`.
- La API web aplica permisos en servicios, cabeceras de seguridad y escape de texto dinámico en su interfaz.
- MySQL Connector/J está en 8.3.0; el aviso revisado CVE-2023-22102 afectaba versiones hasta 8.2.0. No cambié el controlador sin un aviso aplicable confirmado. Referencia: [GHSA de MySQL Connector/J](https://github.com/advisories/GHSA-m6vm-37g8-gqvh).

## Acciones que requieren actualizar secretos del entorno

- Genere una clave aleatoria de 32 bytes Base64 URL-safe y guárdela como `security.totp.encryption.key` en su `config.properties` privado, o como `FARMJM_SECURITY_TOTP_ENCRYPTION_KEY` en Render. Use la misma clave estable en cada instancia y mantenga una copia de respaldo. Sin ella no se pueden validar secretos 2FA cifrados; el primer enrolamiento 2FA queda detenido hasta configurarla.
- La plantilla anterior contenía credenciales reales de MySQL. Rote la contraseña de ese usuario en TiDB y actualice el `config.properties` privado y las variables de Render. Si el archivo se subió a un repositorio público, eliminarlo del último commit no revoca la credencial: rótela.
- Si ejecutó la versión anterior de `sql/farmjm.sql`, cambie la contraseña del usuario local con `sql/rotar_usuario_local.sql`; no vuelva a ejecutar el script de instalación porque elimina la base `farmjm`.

## Limitaciones de verificación

No se ejecutó un escáner completo de dependencias transitivas. Maven no pudo acceder a su repositorio local `C:\.m2\repository` en el intento anterior, y el entorno activo reporta Java 26 mientras `AGENTS.md` requiere JDK 17. Se añadieron pruebas unitarias para cifrado, compatibilidad heredada e integridad AES-GCM, pero su ejecución queda pendiente de Maven/JDK accesibles. No se hicieron cambios en el proveedor de base de datos ni se ejecutaron scripts SQL.
