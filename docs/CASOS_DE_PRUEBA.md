# Inventario de pruebas y matriz de regresión de FarmJM

## Estado de verificación

En la verificación ejecutada con Maven (`mvn test`), se corrieron **63 pruebas unitarias** exitosamente (0 fallos, 0 errores, 0 omitidas).
Se añadieron validaciones y pruebas para:
1. Caso límite de caja negra **CN-02** (limitación de descuentos superiores al 100 % para evitar totales e ITBIS negativos).
2. Cálculo de Cobertura de **Seguro Médico (ARS) y Copago** del paciente en facturación.

| Tipo | Clases localizadas | Pruebas ejecutadas | Requiere BD | Estado |
|---|---|---:|---|---|
| Unitaria (`*Test`) | `TotpTest` (12), `PasswordUtilTest` (8), `PermisosTest` (5), `FacturaTest` (8), `LoteTest` (2), `JsonTest` (6), `FmtTest` (2), `ReglasDeNegocioTest` (17), `TotpSecretProtectorTest` (3) | 63 | No | **Aprobadas (63/63)** |
| Integración (`*IT`) | `ConexionBdIT`, `LoginIT`, `ClienteCrudIT`, `InventarioIT`, `VentaIT`, `DashboardReporteIT` | 8 | Sí, MySQL/MariaDB de prueba | Requiere BD descartable |

`Bd.java` es un auxiliar de los tests de integración, no una clase de pruebas. El conteo refleja las anotaciones encontradas en el código y puede cambiar si se agregan pruebas parametrizadas o dinámicas.

## Ejecutar de forma segura

Pruebas unitarias:

```powershell
mvn test
```

Las pruebas de integración están etiquetadas para ejecutarse solo con `FARMJM_IT=true`. Configura variables de conexión que apunten a una base **desechable de pruebas**, con el esquema cargado; no uses la base de producción. Luego ejecuta:

```powershell
$env:FARMJM_IT='true'
$env:FARMJM_DB_URL='jdbc:mysql://localhost:3306/farmjm_test?useSSL=false&allowPublicKeyRetrieval=true'
$env:FARMJM_DB_USER='usuario_de_pruebas'
$env:FARMJM_DB_PASSWORD='clave_de_pruebas'
mvn verify
```

Registra la fecha, versión/commit, comando, salida de Maven y reportes `target/surefire-reports` y `target/failsafe-reports`. No marques una prueba aprobada si no hay evidencia de esa ejecución.

## Regresión recomendada para POS, inventario y caja

| ID | Flujo a comprobar | Resultado esperado | Evidencia requerida | Estado |
|---|---|---|---|---|
| REG-01 | Inicio de sesión con los cinco roles | Cada cuenta accede solo a los módulos y acciones permitidos | Reporte de permisos por rol | Pendiente de ejecución |
| REG-02 | Factura con descuento e ITBIS | Subtotal, descuento, impuesto y total coinciden con el cálculo | Reporte JUnit y datos de la factura de prueba | Pendiente de ejecución |
| REG-03 | Pago dividido entre efectivo y tarjeta | Los pagos suman el total y solo la porción en efectivo entra al arqueo | Filas de pago y salida de prueba | Pendiente de ejecución |
| REG-04 | Venta con lotes de vencimiento distinto | Se descuentan lotes válidos en orden FEFO; lote vencido o falta de stock se rechaza | Existencias antes/después y detalle de lotes | Pendiente de ejecución |
| REG-05 | Devolución parcial | No excede unidades vendidas, genera nota de crédito y repone existencias según política | Factura, devolución y stock de prueba | Pendiente de ejecución |
| REG-06 | Apertura con fondo inicial y cierre de caja | Fondo + efectivo recibido = esperado; contado y diferencia quedan en arqueo | Caja y arqueo de prueba | Pendiente de ejecución |
| REG-07 | Reporte por fechas, medicamento y cajero | Filas del PDF/CSV corresponden a ventas persistidas y filtro autorizado | Archivos generados en entorno de prueba | Pendiente de ejecución |
| REG-08 | Módulos protegidos | Cambios en POS no rompen inventario, caja, devoluciones ni reportes | Salida de suite unitaria y de integración | Pendiente de ejecución |

## Política para CI y publicación

El repositorio cuenta con el flujo de automatización `.github/workflows/ci.yml`. En cada push y pull request a ramas principales se ejecuta la compilación en JDK 17, la suite de pruebas unitarias y el empaquetado del artefacto `farmjm-2.0.jar`. Las pruebas de integración se reservan para entornos de prueba aislados con MySQL configurado.
