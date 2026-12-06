-- FarmJM: asegura los siete roles del sistema en una base existente.
-- Seguro para repetir: no elimina ni modifica roles o usuarios ya guardados.
INSERT INTO rol (nombre, descripcion)
SELECT 'Administrador', 'Administración completa del sistema'
WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre = 'Administrador');

INSERT INTO rol (nombre, descripcion)
SELECT 'Supervisor', 'Supervisa ventas, inventario, caja y reportes'
WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre = 'Supervisor');

INSERT INTO rol (nombre, descripcion)
SELECT 'Farmacéutico', 'Gestiona ventas, clientes, recetas y atención farmacéutica'
WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre = 'Farmacéutico');

INSERT INTO rol (nombre, descripcion)
SELECT 'Cajero', 'Realiza ventas y operaciones de caja autorizadas'
WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre = 'Cajero');

INSERT INTO rol (nombre, descripcion)
SELECT 'Encargado de Inventario', 'Gestiona medicamentos, lotes, compras y ajustes de existencias'
WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre = 'Encargado de Inventario');

INSERT INTO rol (nombre, descripcion)
SELECT 'Auditor', 'Consulta reportes, indicadores y bitácoras sin modificar operaciones'
WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre = 'Auditor');

INSERT INTO rol (nombre, descripcion)
SELECT 'Auxiliar de Farmacia', 'Consulta medicamentos, clientes y recetas para apoyo de mostrador'
WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre = 'Auxiliar de Farmacia');
