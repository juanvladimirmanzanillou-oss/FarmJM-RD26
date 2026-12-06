# Informe de revisión: demostración, perfiles, QR y navegación

## Ajuste de Dashboard web y roles para Render

- La web ahora presenta el Dashboard con saludo, fecha/hora, atajos disponibles según el rol, estado de conexión y caja, tarjetas KPI, gráfico de tendencia de siete días y alertas, siguiendo la composición de la referencia visual.
- La base del proyecto ya contiene los siete roles en las matrices y los scripts de creación. Se agregó `sql/migracion_roles_completa.sql` para insertar idempotentemente cualquier rol faltante en una base existente; el script conserva usuarios y datos.
- Para que los roles aparezcan en producción, se debe ejecutar esa migración sobre el esquema que usa Render. Guardar y subir el commit a la rama conectada activa el despliegue automático si Auto-Deploy está habilitado.
- La actualización visual del Dashboard es de solo presentación y reutiliza la respuesta existente de `/api/dashboard`; la indicación de conexión se actualiza con una consulta real a `/api/caja`.

## Reparación de menú y reporte PDF en Render

- La captura del reporte mostraba el mensaje de `Errores.bd`, que indica un fallo SQL durante la generación. La imagen no incluye el detalle SQL de Render, así que no permite identificar qué consulta falló con certeza.
- El listado del inventario crítico fue reescrito sin la subconsulta correlacionada con `ORDER BY ... LIMIT 1`, usando joins sobre fechas e identificadores mínimos para escoger el lote más próximo.
- El reporte ahora registra y devuelve la etapa donde se detuvo (ventas, productos vendidos, inventario crítico, bitácora o construcción del PDF). Si el problema persiste tras desplegar, los logs de Render señalan la consulta exacta sin exponer datos del reporte en la pantalla.
- Los menús desplegables ahora se colocan como capas flotantes calculadas desde el botón, fuera del área con desplazamiento horizontal que antes los recortaba. Se pueden cerrar con Escape o al hacer clic fuera.
- Verificación permitida: sintaxis de JavaScript y revisión estática del SQL y del flujo de descarga. No se probaron consultas contra la base de Render, no se desplegó ni se ejecutó una prueba de PDF porque no se dispone del entorno productivo ni de los logs detallados.

## Tema claro, oscuro y automático en la web

- Se añadió un selector de tema al encabezado de la versión web con opciones **Automático del sistema**, **Modo claro** y **Modo oscuro**.
- El primer ingreso sigue `prefers-color-scheme`; las elecciones manuales se guardan en `localStorage`. Si se selecciona automático, el cambio de tema del sistema se aplica en tiempo real.
- Los colores cubren el panel, navegación, formularios, tablas, gráficos, alertas, caja y menús para mantener contraste en ambos temas.

## Compras, usuarios y cobertura ARS en la web
- La navegación web incluye el grupo desplegable **Compras** con recepción, proveedores y compras recientes conectados a los servicios de la aplicación.
- *Usuarios y Roles* muestra usuario, nombre completo, rol, estado, 2FA y estado/fecha de bloqueo. La API asegura los siete perfiles estándar sin duplicarlos ni cambiar usuarios existentes.
- La orden del Punto de Venta incluye aseguradora, afiliado/carnet, autorización electrónica, cobertura y copago. El servidor valida la aseguradora y vuelve a calcular cobertura, ITBIS, total y pagos.
- Las columnas ARS faltantes se agregan de forma no destructiva en `factura`; las definiciones para bases nuevas están en `sql/farmjm.sql` y `sql/farmjm_nube.sql`. El usuario SQL de Render necesita permiso `ALTER TABLE` en la primera factura después de desplegar.
- No se hizo push a GitHub ni se desplegó en Render. El ZIP contiene los cambios preparados para subir a la rama conectada al servicio.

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
