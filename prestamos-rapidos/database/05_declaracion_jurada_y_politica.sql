-- =====================================================================
--  Declaración jurada del cliente. NO destructivo e idempotente.
--  Hibernate (ddl-auto=update) agrega las columnas al arrancar; este script las deja documentadas.
--  Son NULL en las solicitudes anteriores a esta función.
-- =====================================================================
ALTER TABLE solicitudes_prestamo ADD COLUMN IF NOT EXISTS declaracion_jurada         boolean;
ALTER TABLE solicitudes_prestamo ADD COLUMN IF NOT EXISTS declaracion_jurada_fecha   timestamp;
ALTER TABLE solicitudes_prestamo ADD COLUMN IF NOT EXISTS declaracion_jurada_ip      varchar(45);
ALTER TABLE solicitudes_prestamo ADD COLUMN IF NOT EXISTS declaracion_jurada_version varchar(20);

-- Las decisiones automáticas (aprobación / rechazo) las firma el usuario inactivo
-- 'sistema@creditoagil.local', que la aplicación crea sola la primera vez que lo necesita.
-- El rango del comité, el tope según el sueldo y las reglas automáticas NO están en la base de datos:
-- son configuración (application.properties: app.comite.*, app.prestamo.tope-por-ingreso, app.automatizacion.*).

-- El registro con correo verificado tampoco usa tablas: los registros pendientes viven solo en memoria
-- hasta que el código del correo es correcto; recién entonces se insertan usuarios y clientes.
