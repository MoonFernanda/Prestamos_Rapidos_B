-- =====================================================================
--  Módulo de verificación de identidad, ingresos y domicilio
--  Migración NO destructiva (PostgreSQL). Idempotente: se puede ejecutar varias veces.
--  La clase config/MigracionVerificacion aplica automáticamente los pasos 1 a 3 al arrancar;
--  Hibernate (ddl-auto=update) crea las columnas y tablas nuevas. Este script deja todo explícito.
-- =====================================================================

-- 1) Metadatos de los documentos (datos que figuran en la boleta o el recibo)
ALTER TABLE documentos_solicitud ADD COLUMN IF NOT EXISTS tipo_servicio            varchar(10)
    CHECK (tipo_servicio IN ('LUZ', 'AGUA', 'GAS'));
ALTER TABLE documentos_solicitud ADD COLUMN IF NOT EXISTS fecha_emision            date;
ALTER TABLE documentos_solicitud ADD COLUMN IF NOT EXISTS periodo                  varchar(7);
ALTER TABLE documentos_solicitud ADD COLUMN IF NOT EXISTS empleador                varchar(150);
ALTER TABLE documentos_solicitud ADD COLUMN IF NOT EXISTS monto_documento          numeric(12,2);
ALTER TABLE documentos_solicitud ADD COLUMN IF NOT EXISTS titular_documento        varchar(150);
ALTER TABLE documentos_solicitud ADD COLUMN IF NOT EXISTS direccion_documento      varchar(300);
ALTER TABLE documentos_solicitud ADD COLUMN IF NOT EXISTS titular_es_cliente       boolean;
ALTER TABLE documentos_solicitud ADD COLUMN IF NOT EXISTS parentesco_titular       varchar(60);
ALTER TABLE documentos_solicitud ADD COLUMN IF NOT EXISTS coincidencia_direccion   varchar(15)
    CHECK (coincidencia_direccion IN ('COINCIDE', 'PARCIAL', 'NO_COINCIDE', 'SIN_DATOS'));
ALTER TABLE documentos_solicitud ADD COLUMN IF NOT EXISTS similitud_direccion      integer;
ALTER TABLE documentos_solicitud ADD COLUMN IF NOT EXISTS fecha_eliminacion_archivo timestamp;

-- 2) Estado REQUIERE_INFORMACION (20 caracteres) y recibo de luz, agua o gas
ALTER TABLE documentos_solicitud ALTER COLUMN estado_verificacion TYPE varchar(25);
ALTER TABLE documentos_solicitud DROP CONSTRAINT IF EXISTS documentos_solicitud_estado_verificacion_check;
ALTER TABLE documentos_solicitud ADD CONSTRAINT documentos_solicitud_estado_verificacion_check
    CHECK (estado_verificacion IN ('PENDIENTE', 'VALIDADO', 'RECHAZADO', 'REQUIERE_INFORMACION'));

ALTER TABLE documentos_solicitud DROP CONSTRAINT IF EXISTS documentos_solicitud_tipo_check;
UPDATE documentos_solicitud SET tipo = 'RECIBO_SERVICIO', tipo_servicio = COALESCE(tipo_servicio, 'LUZ')
 WHERE tipo = 'RECIBO_LUZ';
ALTER TABLE documentos_solicitud ADD CONSTRAINT documentos_solicitud_tipo_check
    CHECK (tipo IN ('BOLETA_PAGO', 'RECIBO_SERVICIO'));

-- 3) Historial de revisiones de cada documento
CREATE TABLE IF NOT EXISTS revisiones_documento (
    id_revision     bigserial    PRIMARY KEY,
    id_documento    bigint       NOT NULL REFERENCES documentos_solicitud (id_documento),
    estado_anterior varchar(25)  CHECK (estado_anterior IN ('PENDIENTE','VALIDADO','RECHAZADO','REQUIERE_INFORMACION')),
    estado_nuevo    varchar(25)  NOT NULL CHECK (estado_nuevo IN ('PENDIENTE','VALIDADO','RECHAZADO','REQUIERE_INFORMACION')),
    motivo          varchar(500),
    alertas         varchar(1000),
    id_revisor      bigint       REFERENCES usuarios (id_usuario),   -- NULL = acción del cliente
    fecha           timestamp    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_revisiones_documento ON revisiones_documento (id_documento, fecha DESC);

-- 4) Verificaciones de identidad (sin guardar la respuesta del proveedor: minimización de datos)
CREATE TABLE IF NOT EXISTS verificaciones_identidad (
    id_verificacion   bigserial    PRIMARY KEY,
    id_cliente        bigint       NOT NULL REFERENCES clientes (id_cliente),
    proveedor         varchar(40)  NOT NULL,
    modo_prueba       boolean      NOT NULL,
    estado            varchar(20)  NOT NULL CHECK (estado IN ('PENDIENTE','VERIFICADO','RECHAZADO','ERROR_CONSULTA')),
    id_operacion      varchar(100),
    codigo_resultado  varchar(40),
    detalle           varchar(300),
    id_solicitado_por bigint       REFERENCES usuarios (id_usuario),
    fecha_consulta    timestamp    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_verificaciones_cliente ON verificaciones_identidad (id_cliente, fecha_consulta DESC);
