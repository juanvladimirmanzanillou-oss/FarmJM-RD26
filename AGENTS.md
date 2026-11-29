# Reglas de trabajo de FarmJM

## Alcance y proteccion contra regresiones
- Antes de editar, identifica las capas afectadas (UI, servicios, DAO, modelo, SQL y web) y conserva las rutas y contratos existentes.
- Haz cambios pequeños y enfocados. No reescribas módulos ajenos al requerimiento.
- Para ventas, caja, inventario y devoluciones, revisa efectos relacionados: totales/ITBIS, pagos, stock por lote FEFO, permisos y auditoría.
- No cambies el esquema ni ejecutes migraciones destructivas sobre datos existentes sin respaldo y aprobación explícita.

## Verificacion y evidencia
- Usa JDK 17 y Maven, según `pom.xml`.
- Separa pruebas unitarias (`*Test`) de pruebas de integración (`*IT`); estas últimas requieren una base desechable de pruebas.
- No afirmes que una compilación, prueba, despliegue o smoke test pasó sin conservar el resultado de esa ejecución.
- Documenta archivos afectados, causa del cambio, pasos reproducibles, resultado observado y limitaciones en el informe correspondiente.

## Seguridad y publicación
- Nunca incluyas `config.properties`, contraseñas, secretos 2FA, tokens ni datos reales en Git, ZIP, logs o capturas.
- `config.example.properties` debe contener únicamente marcadores y valores locales ficticios.
- No publiques, subas archivos por FTP/SFTP ni ejecutes migraciones remotas sin destino, credenciales aprobadas, respaldo y autorización explícita.
- Para producción, exige una versión revisada, pruebas críticas aprobadas, artefacto identificable, plan de recuperación y verificación posterior.
