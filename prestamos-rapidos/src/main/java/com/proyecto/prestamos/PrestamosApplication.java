package com.proyecto.prestamos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Punto de entrada de la plataforma web de préstamos rápidos.
 * Proyecto académico: no realiza operaciones financieras reales.
 */
@SpringBootApplication
public class PrestamosApplication {

    public static void main(String[] args) {
        SpringApplication.run(PrestamosApplication.class, args);
    }
}
