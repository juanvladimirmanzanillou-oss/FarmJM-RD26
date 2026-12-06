# Informe de revisión: demostración, perfiles, QR y navegación

## Ajuste de Dashboard web y roles para Render

- La web ahora presenta el Dashboard con saludo, fecha/hora, atajos disponibles según el rol, estado de conexión y caja, tarjetas KPI, gráfico de tendencia de siete días y alertas, siguiendo la composición de la referencia visual.
- La base del proyecto ya contiene los siete roles en las matrices y los scripts de creación. Se agregó `sql/migracion_roles_completa.sql` para insertar idempotentemente cualquier rol faltante en una base existente; el script conserva usuarios y datos.
- Para que los roles aparezcan en producción, se debe ejecutar esa migración sobre el esquema que usa Render. Guardar y subir el commit a la rama conectada activa el despliegue automático si Auto-Deploy está habilitado.
- La actualización visual del Dashboard es de solo presentación y reutiliza la respuesta existente de `/api/dashboard`; la indicación de conexión se actualiza con una consulta real a `/api/caja`.

## Hallazgos y cambios

- Se encontró que `config.example.properties` contenía credenciales reales. Se reemplazaron por valores locales ficticios; las credenciales expuestas deben rotarse en el proveedor de base de datos.
- Los logs de Render confirmaron que `FARMJM_SECURITY_TOTP_ENCRYPTION_KEY` no decodifica a 32 bytes; `UsuarioDAO` falla al descifrar el TOTP antes de comprobar la contraseña. `AuthService` ahora valida esa clave antes de consultar la cuenta y devuelve un aviso accionable en vez de un 500 genérico.
- La web no tenía una ruta pública de demostración. El acceso nuevo presenta vistas de solo lectura con datos inventados en el navegador; no crea sesión ni consulta ni modifica MySQL.
- El proyecto tenía cinco roles. Se agregaron `Auditor` (dashboard, reportes y bitácora en consulta) y `Auxiliar de Farmacia` (consulta de inventario, clientes y recetas).
- Se agregó una migración idempotente para instalaciones existentes y se actualizaron los scripts de base nueva.
- El grupo `Inicio` de la aplicación de escritorio ahora es un botón directo al Dashboard; las demás secciones conservan sus menús desplegables.
- El login web incluye un QR hacia `FARMJM_PUBLIC_URL`. Si no se define, usa la URL pública de Render del proyecto.

## Archivos principales

- `src/main/resources/web/app.js` y `app.css`: recorrido público de demostración, QR y presentación responsiva.
- `src/main/java/com/unev/farmjm/web/WebServer.java` y `security/QrPng.java`: generación de QR web.
- `src/main/java/com/unev/farmjm/security/Permisos.java`: matriz de roles.
- `sql/farmjm.sql`, `sql/farmjm_nube.sql`, `sql/migracion_roles_adicionales.sql`: roles de instalación y actualización.
- `src/main/java/com/unev/farmjm/ui/AppShell.java`: Inicio directo.
- `render.yaml` y `README.md`: configuración de URL pública y pasos de despliegue.

## Publicación

1. Ejecutar `sql/migracion_roles_adicionales.sql` una sola vez en la base existente. No ejecutar los scripts completos `farmjm.sql` o `farmjm_nube.sql` sobre una base que contenga datos que se deseen conservar.
2. En Render configurar `FARMJM_PUBLIC_URL` con la URL HTTPS pública del servicio.
3. Guardar y subir los cambios a GitHub. Con auto-deploy activo, Render desplegará la nueva versión.
4. Escanear el QR del login con un teléfono y verificar que abra la misma URL.

## Verificación y límites

- Revisión estática de permisos, rutas API, fuentes de datos de la demostración y nombres de roles.
- `node --check src/main/resources/web/app.js` terminó sin errores de sintaxis.
- La compilación Maven no pudo completarse en este entorno: el acceso al artefacto local de JavaFX `javafx-graphics` fue denegado durante `mvn clean compile`. No se afirma que el paquete Java esté compilado.
- La demostración es una galería navegable con datos ficticios; no ejecuta ventas, cambios de inventario, caja ni consultas reales.
- La base y el despliegue no se modificaron desde aquí. La migración SQL debe ejecutarse por el responsable de la base después de contar con respaldo.
- Las credenciales que estaban en el archivo de ejemplo ya pudieron quedar en el historial de Git; deben rotarse aunque el archivo actual esté limpio.
