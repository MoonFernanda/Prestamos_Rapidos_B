package com.proyecto.prestamos.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Habilita las tareas programadas (política de conservación de documentos). */
@Configuration
@EnableScheduling
public class TareasProgramadasConfig {
}
