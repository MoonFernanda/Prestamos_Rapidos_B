# Matriz de roles y permisos

Generada automáticamente leyendo `@PreAuthorize` y `SecurityConfig`. **Público** = sin sesión; **Sesión** = cualquier usuario autenticado (el servicio además filtra por dueño: el cliente solo ve lo suyo).

| Método | Ruta | Público | Cliente | Analista | Aprobador | Admin | Controlador |
|---|---|:-:|:-:|:-:|:-:|:-:|---|
| GET | `/api/admin/auditoria` | — | — | — | — | ✔ | AdminController.auditoria |
| GET | `/api/admin/ganancias` | — | — | — | — | ✔ | AdminController.ganancias |
| GET | `/api/admin/identidad/estado` | — | — | — | — | ✔ | VerificacionController.estadoIdentidad |
| GET | `/api/admin/resumen` | — | — | — | — | ✔ | AdminController.resumen |
| GET | `/api/admin/roles` | — | — | — | — | ✔ | AdminController.roles |
| GET | `/api/admin/usuarios` | — | — | — | — | ✔ | AdminController.usuarios |
| POST | `/api/admin/usuarios` | — | — | — | — | ✔ | AdminController.crearUsuario |
| PUT | `/api/admin/usuarios/{id}` | — | — | — | — | ✔ | AdminController.actualizarUsuario |
| POST | `/api/auth/2fa/reenviar` | ✔ | ✔ | ✔ | ✔ | ✔ | AuthController.reenviarCodigo |
| POST | `/api/auth/2fa/verificar` | ✔ | ✔ | ✔ | ✔ | ✔ | AuthController.verificarDosFactores |
| POST | `/api/auth/clave/olvido` | ✔ | ✔ | ✔ | ✔ | ✔ | AuthController.olvidoClave |
| POST | `/api/auth/clave/restablecer` | ✔ | ✔ | ✔ | ✔ | ✔ | AuthController.restablecerClave |
| GET | `/api/auth/dni/{dni}` | — | Sesión | Sesión | Sesión | Sesión | DniController.consultar |
| POST | `/api/auth/login` | ✔ | ✔ | ✔ | ✔ | ✔ | AuthController.login |
| GET | `/api/auth/me` | — | Sesión | Sesión | Sesión | Sesión | AuthController.yo |
| POST | `/api/auth/registro` | ✔ | ✔ | ✔ | ✔ | ✔ | AuthController.registro |
| POST | `/api/auth/registro/reenviar` | ✔ | ✔ | ✔ | ✔ | ✔ | AuthController.reenviarRegistro |
| POST | `/api/auth/registro/verificar` | ✔ | ✔ | ✔ | ✔ | ✔ | AuthController.verificarRegistro |
| GET | `/api/buro/{dni}` | — | — | ✔ | ✔ | ✔ | ReporteCrediticioController.consultarBuro |
| GET | `/api/catalogos/declaracion-jurada` | ✔ | ✔ | ✔ | ✔ | ✔ | CatalogoController.declaracionJurada |
| GET | `/api/catalogos/peru` | ✔ | ✔ | ✔ | ✔ | ✔ | CatalogoController.peru |
| GET | `/api/catalogos/politica-credito` | ✔ | ✔ | ✔ | ✔ | ✔ | CatalogoController.politicaCredito |
| GET | `/api/catalogos/roles` | ✔ | ✔ | ✔ | ✔ | ✔ | CatalogoController.roles |
| GET | `/api/catalogos/simulacion` | ✔ | ✔ | ✔ | ✔ | ✔ | CatalogoController.simulacion |
| GET | `/api/clientes/dni/{dni}` | — | — | ✔ | ✔ | ✔ | ClienteController.buscarPorDni |
| GET | `/api/clientes/dni/{dni}/consulta` | — | — | ✔ | ✔ | ✔ | ClienteController.consultaCompleta |
| GET | `/api/clientes/me` | — | ✔ | — | — | — | ClienteController.miPerfil |
| PUT | `/api/clientes/me` | — | ✔ | — | — | — | ClienteController.actualizarMiPerfil |
| PUT | `/api/clientes/me/cuenta-desembolso` | — | ✔ | — | — | — | ClienteController.registrarCuentaDesembolso |
| POST | `/api/clientes/me/identidad/verificar` | — | ✔ | — | — | — | VerificacionController.reintentarMiIdentidad |
| GET | `/api/clientes/me/verificaciones` | — | ✔ | — | — | — | VerificacionController.misVerificaciones |
| PUT | `/api/clientes/{id}/identidad/manual` | — | — | ✔ | — | ✔ | VerificacionController.verificacionManual |
| POST | `/api/clientes/{id}/identidad/verificar` | — | — | ✔ | — | ✔ | VerificacionController.verificarIdentidad |
| GET | `/api/clientes/{id}/verificaciones` | — | — | ✔ | ✔ | ✔ | VerificacionController.verificacionesDe |
| POST | `/api/cuotas/{cuotaId}/pago` | — | ✔ | — | — | ✔ | PrestamoController.pagarCuota |
| GET | `/api/cuotas/{cuotaId}/qr-yape` | — | ✔ | — | — | ✔ | PrestamoController.qrYape |
| GET | `/api/documentos/{id}/archivo` | — | Sesión | Sesión | Sesión | Sesión | DocumentoController.archivo |
| GET | `/api/documentos/{id}/revisiones` | — | Sesión | Sesión | Sesión | Sesión | DocumentoController.revisiones |
| PUT | `/api/documentos/{id}/verificacion` | — | — | ✔ | — | ✔ | DocumentoController.verificar |
| GET | `/api/evaluaciones/{solicitudId}` | — | — | ✔ | ✔ | ✔ | EvaluacionController.ultima |
| POST | `/api/evaluaciones/{solicitudId}` | — | — | ✔ | — | — | EvaluacionController.evaluar |
| GET | `/api/health` | ✔ | ✔ | ✔ | ✔ | ✔ | HealthController.health |
| GET | `/api/pagos` | — | ✔ | — | — | ✔ | PrestamoController.pagos |
| GET | `/api/pagos/identidad-bancaria` | — | ✔ | — | — | ✔ | PrestamoController.identidadBancaria |
| GET | `/api/prestamos` | — | ✔ | — | — | ✔ | PrestamoController.listar |
| GET | `/api/prestamos/{id}` | — | ✔ | — | — | ✔ | PrestamoController.detalle |
| GET | `/api/sbs/{dni}` | — | — | ✔ | ✔ | ✔ | ReporteCrediticioController.consultarSbs |
| GET | `/api/solicitudes` | — | Sesión | Sesión | Sesión | Sesión | SolicitudController.listar |
| POST | `/api/solicitudes` | — | ✔ | — | — | — | SolicitudController.crear |
| GET | `/api/solicitudes/simular` | — | ✔ | — | — | — | SolicitudController.simular |
| GET | `/api/solicitudes/{id}` | — | Sesión | Sesión | Sesión | Sesión | SolicitudController.detalle |
| POST | `/api/solicitudes/{id}/analisis` | — | — | ✔ | — | — | SolicitudController.registrarAnalisis |
| GET | `/api/solicitudes/{id}/constancia-ingresos` | — | Sesión | Sesión | Sesión | Sesión | SolicitudController.constanciaIngresos |
| POST | `/api/solicitudes/{id}/decision` | — | — | — | ✔ | ✔ | SolicitudController.decidir |
| GET | `/api/solicitudes/{id}/declaracion-jurada` | — | Sesión | Sesión | Sesión | Sesión | SolicitudController.declaracionJurada |
| POST | `/api/solicitudes/{id}/desembolso` | — | — | — | — | ✔ | SolicitudController.desembolsar |
| GET | `/api/solicitudes/{id}/documentos` | — | Sesión | Sesión | Sesión | Sesión | DocumentoController.listar |
| POST | `/api/solicitudes/{id}/documentos/{tipo}` | — | ✔ | — | — | — | DocumentoController.reemplazar |
| PUT | `/api/solicitudes/{id}/documentos/{tipo}/datos` | — | ✔ | — | — | — | DocumentoController.declararDatos |
| GET | `/api/solicitudes/{id}/validacion-desembolso` | — | — | ✔ | ✔ | ✔ | SolicitudController.validacionDesembolso |

## Pantallas por rol

| Pantalla | Cliente | Analista | Aprobador | Admin |
|---|:-:|:-:|:-:|:-:|
| `admin/auditoria.html` | — | — | — | ✔ |
| `admin/desembolsos.html` | — | — | — | ✔ |
| `admin/panel.html` | — | — | — | ✔ |
| `admin/prestamos.html` | — | — | — | ✔ |
| `admin/reportes.html` | — | — | — | ✔ |
| `admin/usuarios.html` | — | — | — | ✔ |
| `analista/cliente.html` | — | ✔ | — | — |
| `analista/panel.html` | — | ✔ | — | — |
| `aprobador/decision.html` | — | — | ✔ | ✔ |
| `aprobador/panel.html` | — | — | ✔ | ✔ |
| `cliente/inicio.html` | ✔ | — | — | — |
| `cliente/nueva-solicitud.html` | ✔ | — | — | — |
| `cliente/perfil.html` | ✔ | — | — | — |
| `cliente/prestamo.html` | ✔ | — | — | — |
| `cliente/seguimiento.html` | ✔ | — | — | — |
| `cliente/simulador.html` | ✔ | — | — | — |
