# Aplicación de la guía de agentes, regresión y despliegue a FarmJM

Fecha del análisis: 15 de noviembre de 2026.

## Propósito

La guía propone mantener el comportamiento existente, medir el impacto antes de cambiar, probar rutas relacionadas, registrar evidencia verificable y separar compilación, staging y producción. Este análisis aplica esos criterios al código de FarmJM. Las instrucciones del PDF son criterios de evaluación; no autorizan por sí mismas una publicación, transferencia de archivos o cambio de datos remotos.

## Estado observado en la carpeta FarmJM

| Tema de la guía | Evidencia en FarmJM | Estado |
|---|---|---|
| Arquitectura y separación de módulos | `src/main/java/com/unev/farmjm` separa `dao`, `service`, `model`, `security`, `ui` y `web`. | Presente |
| Protección de módulos y roles | `security/Permisos.java` comprueba permisos en vistas y servicios; hay cinco roles configurados en el código y SQL. | Presente, requiere preservar en cada cambio |
| Regresión automatizada | Hay suites `*Test` y `*IT` bajo `src/test/java`. El recuento estático encuentra 43 anotaciones `@Test` (35 unitarias y 8 de integración); esto no demuestra que se hayan ejecutado en este entorno. | Parcial |
| Evidencia de pruebas | `docs/CASOS_DE_PRUEBA.md` y `README.md` afirman 66 ejecuciones aprobadas y enumeran pruebas; el código actual tiene 43 anotaciones `@Test`. No se verificó un reporte JUnit reciente que sustente el resultado. | Documentación inconsistente; retirar afirmaciones no verificadas |
| Integración continua | No se encontró `.github/workflows/ci.yml` en esta carpeta, aunque el README dice que existe y que ejecuta build, integración y releases. | Pendiente |
| Git / ramas de trabajo | No se encontró `.git` en esta carpeta de proyecto. | Pendiente; inicializar o enlazar el repositorio correcto en GitHub Desktop |
| Secretos de conexión | `.gitignore` excluye `config.properties`, pero la plantilla anterior `config.example.properties` contenía valores de conexión que no eran marcadores. La plantilla se sustituyó por valores de ejemplo ficticios. | Corregido localmente; si el archivo con valores reales se publicó, rotar esas credenciales |
| Despliegue | `Dockerfile` y `render.yaml` describen despliegue web en Render; las variables sensibles se configuran como secretos del servicio. No se encontró flujo SFTP de staging ni evidencia de publicación en esta revisión. | Parcial; no desplegar hasta tener staging y autorización |
| Monitorización y recuperación | Hay logging en `logs/`; no se halló un procedimiento operativo de backup, smoke test y rollback vinculado a versiones de despliegue. | Pendiente de documentar/validar |

## Cambios de proceso incorporados

- Se añadió `AGENTS.md` con reglas para inspeccionar impactos, mantener cambios mínimos, proteger permisos y contratos, verificar efectos en venta/inventario/caja, no exponer secretos y no desplegar ni migrar bases remotas sin autorización.
- Se reemplazó la plantilla de configuración por marcadores seguros. El archivo personal `config.properties` no debe agregarse a Git ni distribuirse.
- Este informe deja separados los hechos observados y las tareas pendientes. No se afirma que las pruebas hayan corrido ni que la aplicación se haya desplegado.

## Matriz de regresión recomendada para los cambios de FarmJM

Antes de aceptar cambios en POS o caja, ejecutar y guardar evidencia de:

1. Autenticación y autorización: acceso válido por cada rol y denegación de acciones fuera de permiso.
2. Factura: subtotal, descuento, ITBIS y total, con uno o varios métodos de pago que sumen el total.
3. Inventario: venta reduce existencias de producto y lotes vigentes en orden FEFO; falta de stock o producto vencido rechaza la operación.
4. Devolución: límite por unidades compradas, nota de crédito y retorno de stock.
5. Caja: apertura con fondo inicial, efectivo esperado, cierre y diferencia del arqueo.
6. Persistencia y reportes: factura, pagos, caja y reportes coinciden en fechas y usuario.

Las pruebas de integración deben ejecutarse solo contra una base de pruebas descartable. Una prueba que no se ejecutó debe reportarse como pendiente, no aprobada.

## Próximos pasos seguros

1. Confirmar que GitHub Desktop apunta a esta carpeta; crear una rama de trabajo antes de implementar cambios adicionales.
2. Corregir `README.md` y `docs/CASOS_DE_PRUEBA.md` para que el inventario de pruebas y las evidencias correspondan a archivos/reportes reales.
3. Agregar un workflow CI para Java 17/Maven: compilar y ejecutar unitarias en cada push/PR; reservar integración para servicio MySQL aislado.
4. Crear un entorno staging con secretos protegidos, backup verificado, versión identificable y smoke tests; producción requiere aprobación humana posterior.
5. Definir rollback por artefacto y migración. No asumir que una reversión de código revierte cambios de base de datos.

## Limitación de esta revisión

Es una inspección estática del PDF y de los archivos disponibles en esta carpeta. No se ejecutaron pruebas, compilaciones, migraciones, sincronizaciones SFTP ni despliegues como parte de este análisis.
