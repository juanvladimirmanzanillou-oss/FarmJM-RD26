# Revisión de demostración y navegación

**Fecha:** 05/12/2026

## Cambios realizados

- Inicio ya no despliega subopciones: el menú lateral y la navegación superior abren directamente el Dashboard.
- El modo Visitante web y de escritorio muestra el nombre Juan Manzanillo, mantiene acceso de solo lectura y permite recorrer las vistas disponibles de cada aplicación.
- En las vistas de demostración se sustituyen nombres de clientes y personal y se ocultan detalles de bitácora que podrían contener información personal.
- Render deja `FARMJM_MODO_DEMO=false` por defecto. La guía indica cómo activarlo solo con una base de demostración sin datos reales.
- Se añadió un script SQL no destructivo para cambiar el nombre visible de una cuenta Administrador existente, conservando usuario, clave y rol. El marcador de username debe reemplazarse antes de ejecutarlo.
- La documentación del proyecto y del acta de pruebas identifica a Juan Manzanillo como autor.

## Verificación y límites

- Revisados los permisos del rol Visitante: puede consultar todos los módulos definidos en la matriz y no puede crear, editar ni eliminar. Las vistas de escritorio ocultan sus acciones de escritura y las exportaciones de demostración no escriben auditoría en MySQL.
- No se inició sesión en una base de datos ni se ejecutó el script SQL.
- La prueba con Maven no pudo completar: el entorno usa Java 26 en vez del JDK 17 del proyecto y, en modo sin conexión, no tiene el plugin `maven-failsafe-plugin:3.2.5` disponible. No se afirma que la compilación o las pruebas unitarias hayan pasado.
- La versión web solo muestra los módulos implementados en su interfaz. La aplicación JavaFX conserva sus módulos adicionales. El modo demo usa la conexión configurada; por eso solo debe apuntar a una base de datos preparada para demostración.
