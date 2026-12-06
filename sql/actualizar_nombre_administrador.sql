-- Cambia solo el nombre visible de la cuenta Administrador.
-- Reemplace el marcador por el username de su propia cuenta antes de ejecutar.
-- No cambia usuario, contraseña, rol ni otros datos.

UPDATE usuario u
JOIN rol r ON r.id_rol = u.id_rol
SET u.nombre = 'Juan',
    u.apellido = 'Manzanillo'
WHERE u.username = 'REEMPLAZAR_USERNAME_ADMIN'
  AND r.nombre = 'Administrador';

SELECT ROW_COUNT() AS administradores_actualizados;
