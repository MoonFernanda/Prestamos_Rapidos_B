package com.proyecto.prestamos.util;

import java.util.List;

/**
 * Funcionalidades de cada rol del sistema. Es la referencia que muestran las pantallas
 * ("Funciones por rol") y coincide con los permisos reales de la API (@PreAuthorize).
 */
public final class FuncionesPorRol {

    public record RolFunciones(String rol, String nombre, String descripcion, List<String> funciones, List<String> restricciones) {
    }

    public static final List<RolFunciones> ROLES = List.of(
            new RolFunciones("ROLE_CLIENTE", "Cliente", "Persona que solicita y paga un préstamo.",
                    List.of(
                            "Registrarse verificando su correo con un código",
                            "Iniciar sesión con contraseña y código de verificación (2FA)",
                            "Mantener su perfil: contacto, ubicación en el Perú y cuenta (CCI) para el desembolso",
                            "Simular y enviar solicitudes dentro del tope (el doble de su sueldo) y con una cuota de hasta 1/3 de su ingreso",
                            "Adjuntar boleta de pago y recibo de servicio, y aceptar la declaración jurada",
                            "Ver el estado de su identidad (DNI) y reintentar la verificación desde su perfil",
                            "Seguir el estado de su solicitud y reemplazar documentos observados",
                            "Ver su préstamo, cronograma y pagar cuotas con Yape (QR), tarjeta o transferencia a la cuenta de Crédito Ágil",
                            "Descargar su declaración jurada y su constancia de ingresos"),
                    List.of("Solo ve sus propios datos", "No puede evaluar, aprobar ni desembolsar")),
            new RolFunciones("ROLE_ANALISTA", "Analista de crédito", "Evalúa las solicitudes y verifica los documentos.",
                    List.of(
                            "Buscar clientes por DNI y consultar SBS y Buró (simulados)",
                            "Ejecutar la evaluación de riesgo y ver las 5 reglas",
                            "Verificar la identidad (DNI): consultar al proveedor o verificarla manualmente con el documento original",
                            "Verificar boleta de pago y recibo de servicio",
                            "Validar, rechazar o pedir información sobre los documentos",
                            "Registrar su análisis: recomendar, no recomendar u observar",
                            "Filtrar solicitudes por estado, riesgo, fechas y montos"),
                    List.of("No decide la aprobación final", "No desembolsa", "No recomienda sin documentos validados")),
            new RolFunciones("ROLE_APROBADOR", "Aprobador del comité", "Decide las solicitudes recomendadas dentro del rango del comité.",
                    List.of(
                            "Revisar el expediente: evaluación, análisis y documentos",
                            "Aprobar o rechazar solicitudes recomendadas dentro de su rango de montos",
                            "Confirmar el rechazo de solicitudes no recomendadas",
                            "Consultar las decisiones tomadas"),
                    List.of("No decide montos por encima del rango del comité (van a Gerencia)",
                            "No modifica evaluaciones ni documentos", "No desembolsa")),
            new RolFunciones("ROLE_ADMIN", "Administrador (Gerencia)", "Administra el sistema y decide los montos mayores.",
                    List.of(
                            "Decidir solicitudes por encima del rango del comité (nivel Gerencia)",
                            "Validar los requisitos de la pasarela (incluida la identidad verificada) y ejecutar el desembolso",
                            "Gestionar usuarios internos y roles",
                            "Consultar préstamos, pagos y auditoría",
                            "Revisar documentos y la constancia de ingresos"),
                    List.of("No puede desactivarse a sí mismo", "No puede desembolsar si falta un requisito de la pasarela")),
            new RolFunciones("SISTEMA", "Sistema (automático)", "Reglas que se ejecutan sin intervención de una persona.",
                    List.of(
                            "Evaluar el riesgo al crear la solicitud",
                            "Rechazar automáticamente las solicitudes de riesgo alto",
                            "Aprobar automáticamente montos pequeños cuando el sueldo alcanza el mínimo",
                            "Verificar el DNI al registrarse y reintentarlo al iniciar sesión si quedó pendiente",
                            "Enviar los códigos de verificación por correo",
                            "Registrar la auditoría de todas las acciones"),
                    List.of("No inicia sesión", "No desembolsa: la pasarela exige documentos validados")));

    private FuncionesPorRol() {
    }
}
