-- FarmJM: agrega perfiles de farmacia a una base existente sin borrar datos.
INSERT INTO rol (nombre, descripcion)
SELECT 'Cajero', 'Gestiona ventas, pagos y apertura y cierre de su caja'
WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre = 'Cajero');

INSERT INTO rol (nombre, descripcion)
SELECT 'Encargado de Inventario', 'Gestiona medicamentos, lotes, compras y ajustes de existencias'
WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre = 'Encargado de Inventario');
