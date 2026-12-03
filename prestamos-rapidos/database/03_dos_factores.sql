-- =====================================================================
--  Verificación en dos pasos (2FA) por correo. NO destructivo e idempotente.
--  Hibernate (ddl-auto=update) crea la tabla al arrancar; este script la deja documentada.
-- =====================================================================
CREATE TABLE IF NOT EXISTS codigos_dos_factores (
    id_codigo      bigserial    PRIMARY KEY,
    id_usuario     bigint       NOT NULL REFERENCES usuarios (id_usuario),
    codigo_hash    varchar(64)  NOT NULL,          -- HMAC-SHA256: el código nunca se guarda
    expira_en      timestamp    NOT NULL,
    intentos       integer      NOT NULL DEFAULT 0,
    usado          boolean      NOT NULL DEFAULT false,
    invalidado     boolean      NOT NULL DEFAULT false,
    ip_solicitud   varchar(45),
    fecha_creacion timestamp    NOT NULL,
    fecha_uso      timestamp
);
CREATE INDEX IF NOT EXISTS idx_codigo_2fa_usuario ON codigos_dos_factores (id_usuario, fecha_creacion);
