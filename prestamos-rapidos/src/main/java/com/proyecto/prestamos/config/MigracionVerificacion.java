package com.proyecto.prestamos.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Migración NO destructiva del módulo de verificación (equivale a database/02_verificacion_documentos.sql).
 * <p>
 * Hibernate 6 crea restricciones CHECK para las columnas de tipo enum y "ddl-auto=update" no las
 * actualiza. Esta clase, solo si hace falta:
 *  0) amplía estado_verificacion a varchar(25) (cabe REQUIERE_INFORMACION);
 *  1) reemplaza los CHECK de documentos_solicitud.tipo y .estado_verificacion por versiones con los
 *     valores nuevos (RECIBO_SERVICIO y REQUIERE_INFORMACION);
 *  2) renombra los registros antiguos RECIBO_LUZ -> RECIBO_SERVICIO marcando tipo_servicio = 'LUZ'.
 * No elimina filas ni columnas. Es idempotente: en una base nueva o ya migrada no hace nada.
 */
@Slf4j
@Component
@Order(0)
@RequiredArgsConstructor
public class MigracionVerificacion implements CommandLineRunner {

    private static final String TABLA = "documentos_solicitud";

    private final JdbcTemplate jdbc;

    @Override
    public void run(String... args) {
        Boolean existe = jdbc.queryForObject("SELECT to_regclass('public." + TABLA + "') IS NOT NULL", Boolean.class);
        if (!Boolean.TRUE.equals(existe)) {
            return;
        }
        ampliarColumna("estado_verificacion", 25);
        asegurarCheck("tipo", List.of("BOLETA_PAGO", "RECIBO_SERVICIO"), "RECIBO_SERVICIO");
        asegurarCheck("estado_verificacion",
                List.of("PENDIENTE", "VALIDADO", "RECHAZADO", "REQUIERE_INFORMACION"), "REQUIERE_INFORMACION");
    }

    /** Amplía un VARCHAR si es más corto que lo que necesita el modelo (no pierde datos). */
    private void ampliarColumna(String columna, int longitud) {
        Integer actual = jdbc.queryForObject("SELECT character_maximum_length FROM information_schema.columns "
                + "WHERE table_schema = 'public' AND table_name = ? AND column_name = ?", Integer.class, TABLA, columna);
        if (actual != null && actual < longitud) {
            jdbc.execute("ALTER TABLE " + TABLA + " ALTER COLUMN " + columna + " TYPE varchar(" + longitud + ")");
            log.info("Migración: {}.{} ampliada a varchar({})", TABLA, columna, longitud);
        }
    }

    /** Si el CHECK de la columna no admite el valor nuevo, lo reemplaza (y migra RECIBO_LUZ si corresponde). */
    private void asegurarCheck(String columna, List<String> valores, String valorNuevo) {
        List<Map<String, Object>> checks = jdbc.queryForList(
                "SELECT conname, pg_get_constraintdef(oid) AS def FROM pg_constraint "
                        + "WHERE conrelid = 'public." + TABLA + "'::regclass AND contype = 'c'");
        boolean actualizado = false;
        for (Map<String, Object> c : checks) {
            String def = String.valueOf(c.get("def"));
            if (def.contains(columna + ")") || def.contains("(" + columna + " ") || def.contains("((" + columna)) {
                if (def.contains(valorNuevo)) {
                    actualizado = true;
                } else {
                    jdbc.execute("ALTER TABLE " + TABLA + " DROP CONSTRAINT \"" + c.get("conname") + "\"");
                    log.info("Migración: se reemplazará la restricción {} ({})", c.get("conname"), columna);
                }
            }
        }
        if (columna.equals("tipo")) {
            int filas = jdbc.update("UPDATE " + TABLA + " SET tipo = 'RECIBO_SERVICIO', "
                    + "tipo_servicio = COALESCE(tipo_servicio, 'LUZ') WHERE tipo = 'RECIBO_LUZ'");
            if (filas > 0) {
                log.info("Migración: {} recibo(s) RECIBO_LUZ pasaron a RECIBO_SERVICIO (servicio LUZ)", filas);
            }
        }
        if (!actualizado) {
            String lista = String.join("', '", valores);
            jdbc.execute("ALTER TABLE " + TABLA + " ADD CONSTRAINT " + TABLA + "_" + columna
                    + "_check CHECK (" + columna + " IN ('" + lista + "'))");
        }
    }
}
