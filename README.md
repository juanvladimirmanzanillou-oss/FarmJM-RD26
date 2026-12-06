# FarmJM — Sistema Integral de Farmacia (Release 2.0)

**Lema:** Tu salud, siempre cerca.

![Logo de Farmacia JM](src/main/resources/images/logo-farmacia-jm.svg)

Aplicación de escritorio **JavaFX 21 + MySQL 8** para una farmacia dominicana, con una **versión web** que reutiliza la misma lógica y la misma base de datos.
Incluye punto de venta con comprobantes fiscales (NCF), compras con recepción por lote, inventario con regla FEFO, caja, clientes, devoluciones, reportes PDF, roles de usuario
y **autenticación de dos factores (2FA)**. La base de datos está alojada en la nube.

> **Proyecto de Programación II (INF-207-01)** · Universidad Nacional Evangélica (UNEV) · Período R3 2026
> Docente: Ing. Carlos Artemio Escalante Lorenzo · Tarea No. 4 — Release 2.0
> Estudiante: Juan Vladimir

| Recurso | Enlace |
|---|---|
| Repositorio | `https://github.com/TU_USUARIO/farmjm` |
| Versión web publicada | `[URL de Render]` |
| Ejecutable (.jar) | `https://github.com/TU_USUARIO/farmjm/releases/latest` |
| Video demostrativo | `[enlace de YouTube no listado o Drive]` |

---

## Contenido
1. [Funcionalidades](#1-funcionalidades)
2. [Tecnologías](#2-tecnologías)
3. [Arquitectura](#3-arquitectura)
4. [Requisitos](#4-requisitos)
5. [Instalación y base de datos](#5-instalación-y-base-de-datos)
6. [Configuración de la conexión](#6-configuración-de-la-conexión)
7. [Ejecución](#7-ejecución)
8. [Usuarios de prueba y 2FA](#8-usuarios-de-prueba-y-2fa)
9. [Roles y permisos](#9-roles-y-permisos)
10. [Seguridad](#10-seguridad)
11. [Diseño adaptable](#11-diseño-adaptable)
12. [Versión web y despliegue](#12-versión-web-y-despliegue)
13. [Ejecutable distribuible](#13-ejecutable-distribuible)
14. [Estructura del proyecto](#14-estructura-del-proyecto)
15. [Pruebas, integración continua y publicación](#15-pruebas-integración-continua-y-publicación)
16. [Solución de problemas](#16-solución-de-problemas)
17. [Limitaciones conocidas](#17-limitaciones-conocidas)
18. [Declaración de uso de inteligencia artificial](#18-declaración-de-uso-de-inteligencia-artificial)

---

## 1. Funcionalidades

| Fase | Funcionalidad |
|---|---|
| 1 | Análisis previo: diagnóstico de la v1.0, plan de mejoras, modelo E-R, matriz de roles y wireframes (ver el PDF de documentación). |
| 2 | **Paleta de colores** definida una sola vez como variables en `.root` de `farmjm.css`; contraste WCAG AA verificado; sin `setStyle()`. |
| 3 | **Modales** (`Stage` con `APPLICATION_MODAL` e `initOwner`) para crear y editar medicamentos, clientes y usuarios; confirmación al eliminar; los errores se muestran dentro del modal y la tabla se actualiza sin reiniciar. |
| 4 | Siete roles: Administrador, Supervisor, Farmacéutico, Cajero, Encargado de Inventario, Auditor y Auxiliar de Farmacia; permisos comprobados en la vista **y** en servicios. |
| 5 | **Login con 2FA**: usuario y contraseña, y luego código TOTP de 6 dígitos (Google o Microsoft Authenticator) con código QR. Las semillas 2FA se protegen con AES-256-GCM. Máximo 3 intentos, bloqueo temporal de 5 minutos y **bitácora** de inicios de sesión exitosos y fallidos. |
| 6 | **Dashboard** con indicadores por rol, tendencia de ventas de siete días, alertas de atención y actividad reciente. La web permite tema claro, oscuro o automático según el sistema. |
| 7 | **Escritorio, tableta y teléfono**: el diseño escucha `scene.widthProperty()` y reorganiza menú, tarjetas y tablas. |
| 8 | **Conexión a la base de datos** con el patrón `ConexionBD → DAO → Servicio → Vista`, `PreparedStatement`, `try-with-resources`, HikariCP, `config.properties` externo y registro de errores en un archivo de log. |
| 9 | **Base de datos en la nube** (MySQL administrado), ejecutable `.jar` y usuario de prueba por rol. |

El inventario permite combinar filtros por medicamento, principio activo, categoría, lote y rango de vencimiento. Los ajustes registran entradas con un lote nuevo y salidas sobre lotes FEFO; cada movimiento actualiza existencias en una transacción y queda auditado. El login usa el logo de cruz botánica y el inicio usa el logo de cápsula; ambas marcas aparecen en escritorio y web junto al lema.

La web incluye una demostración pública de solo lectura con datos ficticios para recorrer los módulos sin iniciar sesión. El inicio de sesión también presenta un QR que abre la dirección web pública configurada.

Además: las ventas, los pagos, el descuento de stock, las cajas, las devoluciones y el número de NCF se **guardan en MySQL** (en la v1.0 solo existían en memoria).

## 2. Tecnologías

| Área | Tecnología |
|---|---|
| Lenguaje y UI | Java 17+, OpenJFX 21.0.13.1, AtlantaFX 2.0.1 (tema Primer Light), CSS de JavaFX |
| Base de datos | MySQL 8 · JDBC (`mysql-connector-j`) · HikariCP |
| Seguridad | jBCrypt (hash de contraseñas) · TOTP RFC 6238 propio · ZXing (código QR) |
| Reportes | OpenPDF |
| Versión web | Servidor HTTP de Java (`com.sun.net.httpserver`), API JSON, HTML + CSS + JavaScript sin librerías |
| Pruebas y construcción | JUnit 5 · Maven (surefire y failsafe) · maven-shade-plugin |
| Automatización y despliegue | GitHub Actions · GitHub Releases · Docker · Render |

## 3. Arquitectura

```
Vista (JavaFX o Web)  →  Servicio  →  DAO  →  ConexionBD (HikariCP)  →  MySQL
        │                   │
        │                   └── Permisos (matriz de roles) y Auditoría
        └── no contiene SQL
```

- **Los servicios** validan el permiso del rol (`Permisos.exigir`), las reglas de negocio y registran la auditoría. La misma capa atiende a la aplicación de escritorio y a la versión web.
- **Los DAO** concentran todo el SQL, siempre con `PreparedStatement`.
- **Los errores de base de datos** se convierten en mensajes amigables y el detalle se guarda en `logs/farmjm.log`.

## 4. Requisitos

- JDK 17 o superior
- Maven 3.9 o superior
- MySQL 8 (local con MySQL Workbench, o una base en la nube)
- Google Authenticator o Microsoft Authenticator en el teléfono
- Git (para clonar) y, opcionalmente, Docker

## 5. Instalación y base de datos

```bash
git clone https://github.com/TU_USUARIO/farmjm.git
cd farmjm
```

El proyecto incluye dos scripts en la carpeta `sql/`:

| Script | Uso |
|---|---|
| `sql/farmjm.sql` | **Local.** Crea la base `farmjm`, las tablas, los roles y datos de ejemplo; configura un usuario MySQL de aplicación con privilegios limitados. |
| `sql/farmjm_nube.sql` | **Nube.** Igual, pero sin `CREATE DATABASE` ni `CREATE USER` (en un servicio administrado la base y el usuario ya existen). Borra y recrea las tablas, por lo que puede repetirse. |
| `sql/migracion_roles_farmacia.sql` | Agrega Cajero y Encargado de Inventario en una instalación existente sin borrar datos. |
| `sql/migracion_roles_adicionales.sql` | Agrega Auditor y Auxiliar de Farmacia sin borrar datos. |
| `sql/migracion_roles_completa.sql` | Asegura los siete perfiles del sistema en una base existente; se puede ejecutar más de una vez. |
| `sql/rotar_usuario_local.sql` | Cambia la contraseña del usuario MySQL local sin borrar la base. Reemplace el marcador antes de ejecutarlo. |

**Base local**
1. Antes de ejecutar el script, cambie el marcador de contraseña de `farmjm_user` en `sql/farmjm.sql` por una clave única y guárdela localmente en `config.properties`.
2. En MySQL Workbench abra `sql/farmjm.sql` y ejecútelo con el rayo.
3. Compruebe con `SHOW TABLES;`.

> **Atención:** `sql/farmjm.sql` elimina y vuelve a crear la base `farmjm`. No lo ejecute sobre una base con información que quiera conservar.

Si ya ejecutó una versión anterior con una contraseña fija para `farmjm_user`, no vuelva a correr el script completo: use `sql/rotar_usuario_local.sql` con una clave nueva y actualice `db.password` en `config.properties`.

**Base en la nube**
1. Cree el servicio MySQL en su proveedor y anote servidor, puerto, base, usuario y contraseña. Verifique que acepte conexiones externas (lista de IP permitidas abierta o con las direcciones necesarias).
2. En MySQL Workbench cree una conexión con esos datos (si el proveedor exige cifrado, en la pestaña **SSL** elija *Require*) y pruebe con **Test Connection**.
3. Seleccione la base (`USE nombre_de_la_base;`), abra `sql/farmjm_nube.sql` y ejecútelo completo.
4. Verifique con `SHOW TABLES;` y `SELECT username FROM usuario;`.

## 6. Configuración de la conexión

Las credenciales **no están en el código**. Copie el archivo de ejemplo y complete sus datos:

```bash
copy config.example.properties config.properties      # Windows
cp config.example.properties config.properties        # Linux / macOS
```

```properties
# MySQL local
db.url=jdbc:mysql://localhost:3306/farmjm?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=America/Santo_Domingo
db.user=USUARIO_LOCAL
db.password=CAMBIAR_POR_UN_SECRETO_LOCAL
security.totp.encryption.key=BASE64_URLSAFE_DE_32_BYTES

# MySQL en la nube (reemplace servidor, puerto y base)
# db.url=jdbc:mysql://SERVIDOR:PUERTO/BASE?sslMode=VERIFY_IDENTITY&serverTimezone=America/Santo_Domingo

db.pool.size=3
db.timeout.ms=10000
log.dir=logs
```

- **`config.properties` está en `.gitignore`:** nunca se sube al repositorio. El repositorio solo contiene `config.example.properties`.
- **Orden de búsqueda:** `-Dfarmjm.config=ruta`, `./config.properties` y `~/.farmjm/config.properties`.
- **Variables de entorno:** `FARMJM_DB_URL`, `FARMJM_DB_USER`, `FARMJM_DB_PASSWORD` y `FARMJM_DB_POOL_SIZE` tienen prioridad sobre el archivo. Se usan al desplegar la versión web.
- **Protección 2FA:** genere 32 bytes aleatorios y codifíquelos en Base64 URL-safe. En Windows PowerShell puede usar:
  ```powershell
  $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
  $bytes = New-Object byte[] 32
  $rng.GetBytes($bytes)
  [Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+','-').Replace('/','_')
  $rng.Dispose()
  ```
  Guarde el resultado como `security.totp.encryption.key` en el `config.properties` privado, o como `FARMJM_SECURITY_TOTP_ENCRYPTION_KEY` en Render. Respáldelo de forma segura y no lo cambie: sin esa clave no se pueden verificar los secretos 2FA cifrados. Las claves antiguas en texto Base32 se migran al primer acceso correcto después de configurar la clave.
  En Render, el valor de `FARMJM_SECURITY_TOTP_ENCRYPTION_KEY` debe ser únicamente la cadena generada; no incluya el nombre de la propiedad, comillas ni espacios. FarmJM verifica que descodifique a exactamente 32 bytes antes de consultar cuentas.
- **Prueba de conexión:** ejecute la clase `com.unev.farmjm.db.ConexionBD`; debe imprimir *Conexión exitosa a la base de datos*.

## 7. Ejecución

**Aplicación de escritorio**
```bash
mvn javafx:run
```

**Versión web (local)**
```bash
mvn -DskipTests package
java -cp target/farmjm-2.0.jar com.unev.farmjm.web.WebServer     # http://localhost:8080
```
Por seguridad escucha solo en `127.0.0.1`. Para un contenedor, use `FARMJM_WEB_HOST=0.0.0.0` únicamente detrás de un proxy TLS confiable. Para cambiar el puerto defina `PORT`.

## 8. Usuarios y 2FA

> Por seguridad, este proyecto no distribuye usuarios iniciales ni contraseñas. Use las cuentas configuradas en su entorno y cambie las credenciales de prueba antes de cualquier uso real.

**Activación del 2FA (primer ingreso de cada usuario)**
1. Escriba usuario y contraseña.
2. Aparece un código QR: escanéelo con Google Authenticator o Microsoft Authenticator (o escriba la clave manual).
3. Escriba el código de 6 dígitos que muestra la aplicación.
4. En los siguientes ingresos solo se pide el código.

El administrador puede **restablecer el 2FA** de cualquier usuario en *Usuarios y Roles*. La hora del equipo y la del teléfono deben estar sincronizadas.

## 9. Roles y permisos

V = ver, C = crear, E = editar, D = eliminar, R = reportar. Se valida en la interfaz (menú y botones) y en la capa de servicio.

| Módulo | Administrador | Supervisor | Farmacéutico | Cajero | Encargado de Inventario | Auditor | Auxiliar de Farmacia |
|---|---|---|---|---|---|---|---|
| Dashboard | V C E D R | V | V | V | V | V | — |
| Compras | V C E D R | V C R | — | — | V C R | — | — |
| Punto de Venta (POS) | V C E D R | V C | V C | V C | — | — | — |
| Inventario & Lotes | V C E D R | V C E R | V | V | V C E R | — | V |
| Clientes | V C E D R | V C E | V C E | V C E | — | — | V |
| Arqueo & Cierre de Caja | V C E D R | V C E | V C E | V C E | — | — | — |
| Recetas / Controlados | V C E D R | V C | V | — | — | — | V |
| Devoluciones (NC) | V C E D R | V C | V C | — | — | — | — |
| Reportes | V C E D R | V R | V R | V R | V R | V R | — |
| Usuarios y Roles | V C E D R | — | — | — | — | — | — |
| Auditoría & Logs | V C E D R | V | — | — | — | V | — |

**Reporte PDF por rol** (con encabezado: nombre del sistema, fecha, usuario y rol; filtro por rango de fechas)
- Farmacéutico: solo sus ventas.
- Supervisor: ventas de todos los usuarios, resumen por usuario e inventario crítico.
- Administrador: lo anterior más la bitácora de accesos.

## 10. Seguridad

- **Primer factor:** usuario y contraseña, validados contra el hash BCrypt guardado en MySQL.
- **Segundo factor:** código TOTP (RFC 6238, HMAC-SHA1, 6 dígitos, 30 segundos). La semilla se guarda cifrada con AES-256-GCM en la base de datos, usando una clave externa a MySQL. Los secretos heredados en texto Base32 se migran después de validar un código correcto. La clave de cifrado debe respaldarse y conservarse.
- **Intentos y bloqueo:** 3 intentos fallidos (entre contraseña y código) bloquean la cuenta 5 minutos. El contador vive en la base de datos, por lo que reiniciar el programa no lo reinicia.
- **Bitácora:** tabla `bitacora_acceso` con usuario, fecha y hora, resultado y detalle; se consulta en *Auditoría & Logs*. La tabla `log_actividad` registra las acciones importantes.
- **Inyección SQL:** todas las consultas usan `PreparedStatement`.
- **Permisos:** `Permisos.exigir(...)` en los servicios; manipular la interfaz no basta para saltarse un permiso.
- **Versión web:** por defecto solo escucha en `127.0.0.1`; Render configura la interfaz interna tras su terminación TLS. Las solicitudes JSON se limitan a 1 MB, las sesiones usan token aleatorio con vencimiento, hay cabeceras de seguridad y el texto dinámico se escapa antes de mostrarse.
- **Secretos:** no suba `config.properties`, la clave de cifrado 2FA ni credenciales de bases de datos a GitHub. La plantilla solo contiene marcadores.

## 11. Diseño adaptable

| Modo | Ancho de la ventana | Menú | Indicadores | Tablas |
|---|---|---|---|---|
| Escritorio | ≥ 1100 px | Lateral completo | 4 columnas | Todas las columnas |
| Tableta | 700 – 1099 px | Lateral compacto | 2 columnas | Columnas principales |
| Teléfono | < 700 px | Barra inferior | 1 columna | Solo las esenciales |

En la aplicación de escritorio los atajos para tomar las capturas de evidencia son: `Ctrl+1` 1366×768 · `Ctrl+2` 1024×768 · `Ctrl+3` 768×1024 · `Ctrl+4` 412×915. Otros atajos: `F2` POS / facturar · `F4` caja · `F8` inventario.

## 12. Versión web y despliegue

La versión web ofrece Dashboard, Punto de Venta, Inventario, Compras y proveedores, Clientes, Caja, Reportes PDF, Usuarios y Roles y Auditoría, con los mismos roles, el mismo 2FA y la misma base de datos. El Punto de Venta incluye cobertura ARS, afiliado, autorización y cálculo del copago. La tabla de usuarios muestra usuario, nombre, rol, estado, 2FA y bloqueo. El tema permite elegir **Automático del sistema**, **Claro** u **Oscuro**; la preferencia se guarda en el navegador. El botón **Explorar demostración** abre una vista de solo lectura, basada únicamente en datos de muestra del navegador. No crea sesión y no lee registros de MySQL. El QR de acceso abre `FARMJM_PUBLIC_URL`.

**Despliegue en Render (plan gratuito) con la base en la nube**
1. Suba el repositorio a GitHub (el `Dockerfile` y `render.yaml` están en la raíz).
2. En render.com cree un **Web Service**, elija el repositorio, *Language: Docker* e *Instance Type: Free*.
3. En *Advanced* ponga **Health Check Path** `/health`.
4. En MySQL Workbench, conéctese a la base indicada por `FARMJM_DB_URL`, seleccione ese esquema y ejecute `sql/migracion_roles_completa.sql` si faltan perfiles. El script no borra usuarios ni roles existentes. La web también asegura estos perfiles sin duplicados cuando se abre *Usuarios y Roles*.
5. Configure `FARMJM_DB_URL`, `FARMJM_DB_USER`, `FARMJM_DB_PASSWORD`, `FARMJM_DB_POOL_SIZE` (valor `3`), `FARMJM_SECURITY_TOTP_ENCRYPTION_KEY` como variable secreta y `FARMJM_PUBLIC_URL` con la URL HTTPS pública del servicio. `render.yaml` declara estos valores sin incluir secretos.
   Si los logs muestran que la clave 2FA debe contener exactamente 32 bytes, el valor de `FARMJM_SECURITY_TOTP_ENCRYPTION_KEY` está vacío, truncado o no es Base64 URL-safe válido. Pegue solo la cadena generada, sin nombre de propiedad ni comillas. Use la misma clave que cifra los secretos TOTP guardados en esa base; cambiarla puede impedir descifrarlos.
6. Guarde los cambios, cree un commit y súbalo a la rama conectada al servicio. Si Render tiene Auto-Deploy activo, iniciará el despliegue al recibir ese commit; de lo contrario, pulse **Deploy latest commit**.
7. Al terminar, abra la URL de Render y verifique Dashboard, menús, tema, Compras y Punto de Venta. La tabla de *Usuarios y Roles* muestra usuario, nombre, rol, estado, 2FA y bloqueo.
   La primera factura agrega las columnas ARS que falten en `factura` mediante una actualización aditiva; el usuario SQL necesita permiso `ALTER TABLE`. No se eliminan ni se modifican facturas existentes.
   Si el PDF falla, la aplicación identifica ahora la etapa de consulta en el mensaje y en los logs de Render (ventas, productos, inventario o bitácora). Revise el registro del mismo minuto del intento.

> **Plan gratuito:** Render apaga el servicio tras unos 15 minutos sin visitas y la primera visita posterior tarda cerca de un minuto; al apagarse se pierden las sesiones abiertas. Abra la página unos minutos antes de una demostración.

## 13. Ejecutable distribuible

```bash
mvn clean package                    # genera target/farmjm-2.0.jar con todas las dependencias
java -jar target/farmjm-2.0.jar      # coloque config.properties en la carpeta desde donde ejecuta
```

Instalador con `jpackage` (Windows):
```bash
jpackage --type exe --name FarmJM --app-version 2.0 --input target --main-jar farmjm-2.0.jar ^
         --main-class com.unev.farmjm.Launcher --win-shortcut --win-menu
```
`config.properties` debe quedar junto al ejecutable o en `%USERPROFILE%\.farmjm\config.properties`.

## 14. Estructura del proyecto

```
farmjm/
├── pom.xml · Dockerfile · render.yaml · config.example.properties · .gitignore
├── sql/
│   ├── farmjm.sql                    script local (BD + usuario + tablas + datos)
│   └── farmjm_nube.sql               script para la nube (solo tablas y datos)
├── docs/                             diagrama E-R y scripts que lo generan
└── src/main/
    ├── java/com/unev/farmjm/
    │   ├── MainApp.java · Launcher.java · Estado.java
    │   ├── config/    AppConfig (lee config.properties y variables de entorno)
    │   ├── db/        ConexionBD (pool HikariCP)
    │   ├── dao/       UsuarioDAO, MedicamentoDAO, FacturaDAO, CajaDAO, DashboardDAO, ReporteDAO ...
    │   ├── service/   AuthService, UsuarioService, MedicamentoService, FacturaService, ReporteService ...
    │   ├── security/  Permisos, PasswordUtil (BCrypt), Totp (RFC 6238), QrUtil, QrPng
    │   ├── model/     25 clases del diagrama UML
    │   ├── ui/        LoginView, DosFactoresView, DashboardView, AppShell, vistas y modales
    │   ├── util/      Async (Task), Log, Fmt
    │   └── web/       WebServer (API JSON y archivos estáticos), Json
    └── resources/
        ├── css/farmjm.css            paleta en variables .root
        └── web/                      index.html, app.css, app.js
```

## 15. Pruebas, integración continua y publicación

### 15.1 Pruebas automáticas (JUnit 5)
En el código fuente se encontraron **43 anotaciones `@Test`**: 35 en clases unitarias y 8 en clases de integración. Esto es un inventario estático, no evidencia de una ejecución reciente. Hay 8 clases `*Test` y 5 clases `*IT`; `Bd.java` es un auxiliar de integración.

| Tipo | Clases | Cantidad | Necesita base de datos |
|---|---|---|---|
| Unitarias (`*Test`) | `TotpTest`, `PasswordUtilTest`, `PermisosTest`, `FacturaTest`, `LoteTest`, `JsonTest`, `FmtTest`, `ReglasDeNegocioTest` | 35 anotaciones | No |
| Integración (`*IT`) | `ConexionBdIT`, `LoginIT`, `ClienteCrudIT`, `InventarioIT`, `VentaIT`, `DashboardReporteIT` | 8 | Sí (MySQL con el script cargado) |

Las pruebas cubren áreas de seguridad, reglas de negocio, facturación, lotes, formato y JSON. La integración requiere una base de datos de prueba y está condicionada por `FARMJM_IT=true`. El inventario y la matriz de regresión están en [`docs/CASOS_DE_PRUEBA.md`](docs/CASOS_DE_PRUEBA.md). No se deben presentar resultados como aprobados sin conservar la salida real de la ejecución.

```bash
mvn test                      # solo pruebas unitarias (no requiere base de datos)
```

**Pruebas de integración.** Corren únicamente si se define `FARMJM_IT=true`. Los datos de conexión llegan por variables de entorno. Use **una base de pruebas**, nunca datos reales. Confirme el aislamiento y restablezca la base de prueba antes de ejecutar.
```powershell
$env:FARMJM_IT='true'
$env:FARMJM_DB_URL='jdbc:mysql://localhost:3306/farmjm?useSSL=false&allowPublicKeyRetrieval=true'
$env:FARMJM_DB_USER='farmjm_user'
$env:FARMJM_DB_PASSWORD='SU_CLAVE_LOCAL'
mvn verify
```

### 15.2 Integración continua y publicación
En la carpeta revisada no se encontró `.github/workflows/ci.yml` ni metadatos `.git`. Por tanto, no hay evidencia aquí de GitHub Actions, releases automáticas o una rama de despliegue. Antes de publicar, enlaza la carpeta correcta con GitHub Desktop, crea un workflow de compilación y pruebas para Java 17, y usa una base MySQL aislada para integración. Mantén staging y producción como pasos separados con respaldo, autorización y rollback documentados. No se ha realizado un despliegue como parte de esta entrega.

### 15.3 Empaquetado y ejecución
El proyecto usa Maven y el plugin Shade para crear un JAR ejecutable. Confirma el nombre generado en `target/` después de compilar. La configuración local se crea desde `config.example.properties`; sustituye los marcadores y conserva `config.properties` fuera de Git y de los ZIP compartidos.

### 15.4 Ejecutar el JAR local
Tras una compilación correcta, confirme el artefacto en `target/`. La ejecución requiere Java compatible y configuración local:
1. Cree `config.properties` desde `config.example.properties` y sustituya los marcadores.
2. Configure una base MySQL de prueba o autorizada.
3. Ejecute `java -jar target/farmjm-2.0.jar` desde la carpeta del proyecto.
4. Registre la versión y conserve los mensajes de inicio y cualquier error. No hay evidencia en esta carpeta de una release publicada ni de un paquete portátil de Windows.

Para el intercambio de pruebas en clase, el autor entrega los datos de una **base de pruebas** por un canal privado (por ejemplo, Teams), nunca en el repositorio. No use datos reales ni borre registros del proyecto del compañero.

## 16. Solución de problemas

El detalle técnico de cualquier error queda en `logs/farmjm.log`.

| Síntoma | Causa probable y solución |
|---|---|
| *No se encontró config.properties* | El archivo no existe o se ejecuta desde otra carpeta. Cópielo desde `config.example.properties` en la carpeta del proyecto. |
| *Access denied for user* | Usuario o contraseña incorrectos (revise que el host sea el del mismo servicio que la contraseña). Copie la clave con el icono de copiar del panel del proveedor. |
| *Communications link failure* o tiempo agotado | Servidor o puerto mal escritos, base apagada o sin acceso externo, o una red que bloquea el puerto. |
| Error de SSL | Verifique `sslMode=REQUIRED`; si el proveedor lo exige, el cifrado debe estar activo. |
| *Public Key Retrieval is not allowed* | Agregue `&allowPublicKeyRetrieval=true` a la URL. |
| Error de tabla inexistente | No se importó `sql/farmjm_nube.sql` en la base. |
| El código 2FA siempre falla | La hora del equipo o del teléfono no está sincronizada. |
| PowerShell: *no se reconoce como nombre de un cmdlet* al definir una variable | El valor debe ir entre comillas simples: `$env:FARMJM_DB_PASSWORD='valor'`. |
| *Address already in use* | Otro programa usa el puerto; defina `PORT` con otro número. |

## 17. Limitaciones conocidas

- En la versión web no están los módulos de Recetas y Devoluciones.
- En la aplicación de escritorio, **Recetas** usa datos de ejemplo en memoria y la lista de **Devoluciones** muestra solo las emitidas en la sesión actual (las notas de crédito sí se guardan en MySQL).
- La eliminación de medicamentos y clientes es lógica (campo `activo`) para no romper facturas anteriores.
- Los reportes se exportan en PDF y las ventas por medicamento/cajero también en CSV; las recetas del módulo de control especial todavía se muestran con datos de demostración.
- La versión web en el plan gratuito de Render se apaga por inactividad y no conserva sesiones entre reinicios.

## 18. Declaración de uso de inteligencia artificial

Conforme a las normas de la tarea, se declara el uso de una herramienta de IA como apoyo.

| Herramienta | Fase | Qué hizo la herramienta | Qué hizo y revisó el estudiante |
|---|---|---|---|
| Claude (Anthropic) | 1 y 2 | Borrador del análisis previo, diagrama E-R, wireframes, paleta y verificación de contraste | *[Escriba qué revisó, corrigió o decidió]* |
| Claude (Anthropic) | 3 a 7 | Código de modales, roles y permisos, 2FA, dashboard, reportes y diseño adaptable; CSS con variables | *[Escriba qué probó, qué cambió y qué entendió]* |
| Claude (Anthropic) | 8 y 9 | Capa DAO/servicio, scripts SQL (local y nube), configuración, guía de conexión a la nube | *[Escriba la configuración que realizó: base en la nube, pruebas de conexión]* |
| Claude (Anthropic) | Extra | Versión web (servidor, API e interfaz), `Dockerfile` y guía de despliegue | *[Escriba qué desplegó y probó]* |

**El estudiante debe poder explicar cualquier parte del código durante la revisión.** Complete la última columna con sus propias palabras antes de entregar.

---

© Proyecto académico — UNEV, Programación II, R3 2026.

