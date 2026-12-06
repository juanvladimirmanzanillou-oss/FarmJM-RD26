# Acta de pruebas cruzadas en clase

> Complete esta acta durante la práctica presencial. Use únicamente **usuarios y datos de prueba**: no use datos personales reales ni borre registros del proyecto evaluado.

## 1. Datos generales
| Campo | Valor |
|---|---|
| Proyecto evaluado | FarmJM — Sistema Integral de Farmacia |
| Autor del proyecto | Juan Manzanillo |
| Compañero evaluador (nombre) | |
| Fecha y hora | |
| Versión evaluada (etiqueta de la release) | |
| Enlace del repositorio | |
| Enlace del artefacto descargado | |
| Sistema operativo y versión de Java del evaluador | |

## 2. Descarga y ejecución (siguiendo solo el README)
| Paso | ¿Funcionó? (Sí/No) | Observaciones |
|---|---|---|
| Descargar el JAR de la release | | |
| Crear `config.properties` con la base de pruebas | | |
| Ejecutar `java -jar` y ver la pantalla de login | | |
| Iniciar sesión con un usuario de prueba y activar el 2FA | | |
| Navegar por Dashboard, Inventario, Clientes y POS | | |
| Revisar las pruebas JUnit del repositorio (`mvn test`) | | |

## 3. Casos de prueba aplicados
Formato: ID | tipo | módulo | datos de entrada | resultado esperado | resultado obtenido | estado | evidencia y observaciones.

### 3.1 Pruebas unitarias adicionales (el evaluador las propone o ejecuta)
| ID | Tipo | Módulo | Datos de entrada | Resultado esperado | Resultado obtenido | Estado | Evidencia / observaciones |
|---|---|---|---|---|---|---|---|
| CN-01 | Unitaria, **caja negra** (particiones de equivalencia) | Clientes: teléfono | Partición válida `809-555-0111`; partición inválida corta `12345`; partición inválida con letras `809-ABC-0111` | La válida se acepta (se guarda en la base); las dos inválidas muestran "El teléfono no es válido." | | | |
| CN-02 | Unitaria, **caja negra** (valores límite) | Reglas de descuento | Descuento 0 %, 100 % y 101 % sobre 1000.00 | 1180.00, 0.00 y -11.80 (el modelo no limita el descuento a 100 %: documentar como hallazgo) | | | |
| UT-EV | Unitaria | Utilidades: formato | `Fmt.dinero(-5.5)` | `RD$ -5.50` | | | |

### 3.2 Pruebas de integración (al menos dos)
| ID | Tipo | Módulo | Pasos y datos de entrada | Resultado esperado | Resultado obtenido | Estado | Evidencia / observaciones |
|---|---|---|---|---|---|---|---|
| II-01 | Integración (interfaz → servicio → BD) | Clientes | 1) Registrar el cliente "Cliente Evaluador" con documento `001-0000000-0`. 2) Buscarlo en la tabla. 3) Editar su teléfono a `809-555-0000`. 4) Verificarlo en MySQL (`SELECT * FROM cliente`). | Se registra, aparece en la tabla, se actualiza y la base refleja el cambio | | | |
| II-02 | Integración (POS → servicio → BD → reporte) | Ventas y reportes | 1) Abrir caja. 2) Facturar 2 unidades de un medicamento con descuento. 3) Comprobar el NCF y el stock descontado. 4) Generar el reporte PDF del día. | Factura con NCF, stock menor en 2 y la factura aparece en el PDF | | | |

## 4. Errores detectados
| # | Descripción | Gravedad (alta/media/baja) | Cómo reproducirlo |
|---|---|---|---|
| 1 | | | |
| 2 | | | |

## 5. Recomendaciones del evaluador
-
-

## 6. Respuesta del autor: qué corregiría y por qué
-
-

## 7. Firmas
| Evaluador | Autor |
|---|---|
| | |
