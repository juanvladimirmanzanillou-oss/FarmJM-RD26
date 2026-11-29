-- Rotación no destructiva del usuario local de la aplicación.
-- Cambie el marcador por una contraseña única antes de ejecutar.
ALTER USER 'farmjm_user'@'localhost'
  IDENTIFIED BY 'CAMBIAR_ANTES_DE_EJECUTAR_A1!';

-- Después, actualice db.password en el config.properties local.
