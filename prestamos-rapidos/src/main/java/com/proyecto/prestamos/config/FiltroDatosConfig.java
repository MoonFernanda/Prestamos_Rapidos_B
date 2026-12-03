package com.proyecto.prestamos.config;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.Module;
import com.fasterxml.jackson.databind.BeanProperty;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.deser.ContextualDeserializer;
import com.fasterxml.jackson.databind.deser.std.StdScalarDeserializer;
import com.fasterxml.jackson.databind.deser.std.StringDeserializer;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.proyecto.prestamos.validacion.FiltroTextoEntrada;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

/**
 * Filtro de datos de entrada en un único punto, para todos los controladores:
 *  1) JSON (@RequestBody / @RequestPart): cada String pasa por FiltroTextoEntrada al deserializarse.
 *  2) Parámetros y formularios (@RequestParam / @ModelAttribute): ver FiltroParametrosAdvice.
 */
@Configuration
public class FiltroDatosConfig {

    /** Spring Boot registra automáticamente todo bean Module en su ObjectMapper (sin quitar los demás). */
    @Bean
    public Module filtroTextoJson() {
        SimpleModule modulo = new SimpleModule("filtro-texto-entrada");
        modulo.addDeserializer(String.class, new TextoFiltrado(true));
        return modulo;
    }

    /** Deserializador de String que limpia el texto, salvo en campos de contraseña. */
    static final class TextoFiltrado extends StdScalarDeserializer<String> implements ContextualDeserializer {

        private final boolean filtrar;

        TextoFiltrado(boolean filtrar) {
            super(String.class);
            this.filtrar = filtrar;
        }

        @Override
        public String deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
            String valor = StringDeserializer.instance.deserialize(p, ctxt);
            return filtrar ? FiltroTextoEntrada.limpiar(valor) : valor;
        }

        @Override
        public JsonDeserializer<?> createContextual(DeserializationContext ctxt, BeanProperty propiedad) {
            boolean excluido = propiedad != null && FiltroTextoEntrada.esCampoExcluido(propiedad.getName());
            return excluido ? new TextoFiltrado(false) : this;
        }
    }
}
