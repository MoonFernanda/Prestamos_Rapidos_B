-- =====================================================================
-- Plataforma web de préstamos rápidos - Creación de la BD (PostgreSQL)
-- Ejecutar UNA sola vez conectado como el usuario "postgres"
-- (pgAdmin > Query Tool sobre la BD "postgres", o psql).
-- Las TABLAS las crea Hibernate al arrancar la aplicación.
-- =====================================================================
CREATE USER prestamos_app WITH PASSWORD 'Prestamos2026!';

CREATE DATABASE prestamos_rapidos
    OWNER prestamos_app
    ENCODING 'UTF8'
    TEMPLATE template0;
