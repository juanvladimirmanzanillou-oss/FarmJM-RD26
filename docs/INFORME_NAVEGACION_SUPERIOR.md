# Informe: navegación superior desplegable y Dashboard

## Cambios aplicados

Se conserva la propuesta 3 como navegación principal de escritorio. La segunda franja superior presenta menús desplegables por área; elegir una opción abre su pantalla correspondiente. Inicio ofrece accesos directos a secciones del Dashboard. Facturación enlaza venta con carrito y pago, apertura de caja y arqueo/cierre. Las opciones disponibles respetan los permisos del rol.

Se eliminó del Dashboard el bloque **Accesos rápidos** y las tarjetas Nueva factura, Caja abierta, Arqueo de caja e Inventario. El Dashboard mantiene sus indicadores, gráficos, alertas y actividad reciente.

En tabletas se conserva la navegación lateral y en teléfonos la barra inferior. El menú del área activa queda resaltado y los estilos se adaptan al modo oscuro.

## Archivos afectados

- `src/main/java/com/unev/farmjm/ui/AppShell.java`: navegación superior, rutas a pantallas y comportamiento adaptativo.
- `src/main/java/com/unev/farmjm/ui/DashboardView.java`: retirada de los accesos rápidos.
- `src/main/resources/css/farmjm.css`: estilos de los menús desplegables y estados para temas claro y oscuro.
- `docs/INFORME_SUBMENU_INICIO.md`: nota que identifica el informe anterior como histórico.
- `config.example.properties`: marcadores seguros en lugar de los datos de conexión locales.

## Navegación disponible

- **Inicio:** Dashboard, resumen, ventas, inventario/alertas y actividad reciente.
- **Inventario:** medicamentos y lotes.
- **Compras:** registrar compra.
- **Facturación:** venta, apertura de caja y arqueo/cierre.
- **Operaciones:** clientes, recetas/controlados y devoluciones.
- **Reportes:** reportes y auditoría/accesos.
- **Administración:** usuarios y roles.

Cada destino abre una vista existente. No se modificaron los servicios, la base de datos ni la matriz de permisos.

## Verificación y empaquetado

No se ejecutaron pruebas. La compilación sigue sin verificarse: el intento anterior de `mvn -DskipTests compile` fue bloqueado por el acceso denegado al repositorio local Maven `C:\.m2\repository`; el entorno reporta Java 26 y el proyecto indica JDK 17.

El ZIP excluye `config.properties`, `logs/`, `target/`, `.git/` y otros archivos locales. Incluye una plantilla de configuración con marcadores.
