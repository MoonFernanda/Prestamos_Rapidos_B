-- Ejecutar CONECTADO A LA BASE prestamos_rapidos como superusuario (postgres).
-- Corrige: "ERROR: permission denied for table solicitudes_prestamo" al iniciar el backend.
-- Causa: las tablas las creó otro usuario (postgres) y prestamos_app no tiene permisos sobre ellas.

GRANT USAGE, CREATE ON SCHEMA public TO prestamos_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO prestamos_app;
GRANT USAGE, SELECT, UPDATE ON ALL SEQUENCES IN SCHEMA public TO prestamos_app;

-- Para las tablas que se creen después con postgres:
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO prestamos_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT USAGE, SELECT, UPDATE ON SEQUENCES TO prestamos_app;

-- Opcional (recomendado si el backend usa ddl-auto=update): que prestamos_app sea el dueño de las tablas,
-- así Hibernate puede agregar columnas nuevas.
DO $$
DECLARE t record;
BEGIN
  FOR t IN SELECT tablename FROM pg_tables WHERE schemaname = 'public' LOOP
    EXECUTE format('ALTER TABLE public.%I OWNER TO prestamos_app', t.tablename);
  END LOOP;
END $$;
