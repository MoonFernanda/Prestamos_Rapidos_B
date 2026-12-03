-- =====================================================================
--  Ubicación en el Perú y cuenta para el desembolso (pasarela). NO destructivo e idempotente.
--  Hibernate (ddl-auto=update) agrega las columnas al arrancar; este script las deja documentadas.
-- =====================================================================
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS departamento          varchar(40);
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS provincia             varchar(60);
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS distrito              varchar(60);
-- CCI de 20 dígitos (entidad BCRP + oficina + cuenta + control). Dato financiero: se muestra enmascarado.
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS cci_desembolso        varchar(20);
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS fecha_registro_cuenta timestamp;
ALTER TABLE clientes DROP CONSTRAINT IF EXISTS ck_clientes_cci_formato;
ALTER TABLE clientes ADD CONSTRAINT ck_clientes_cci_formato CHECK (cci_desembolso IS NULL OR cci_desembolso ~ '^[0-9]{20}$');
