-- FarmJM: agrega perfiles de solo consulta a una base existente sin borrar datos.
INSERT INTO rol (nombre, descripcion)
SELECT 'Auditor', 'Consulta reportes, indicadores y bitácoras sin modificar operaciones'
WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre = 'Auditor');

INSERT INTO rol (nombre, descripcion)
SELECT 'Auxiliar de Farmacia', 'Consulta medicamentos, clientes y recetas para apoyo de mostrador'
WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre = 'Auxiliar de Farmacia');
