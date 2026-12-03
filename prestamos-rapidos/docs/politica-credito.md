# Política de crédito, automatización y registro verificado

Todas las reglas están en `application.properties` y se publican (sin datos personales) en
`GET /api/catalogos/politica-credito`. La pantalla **Funciones por rol** las muestra.

## 1. Rango del comité
| Monto de la solicitud recomendada | Quién decide |
|---|---|
| Desde el monto mínimo (S/ 300) hasta `app.comite.monto-maximo` (S/ 20,000) | **Comité** (rol Aprobador) |
| Por encima de S/ 20,000 | **Gerencia** (rol Administrador) |

`POST /api/solicitudes/{id}/decision` responde 403 si quien decide no es del nivel que corresponde.
El Administrador usa la misma bandeja del comité (menú *Decisiones de Gerencia*).

## 2. Tope según el sueldo: el doble, siempre (`app.prestamo.tope-por-ingreso=0:2`)
Sin importar cuánto gane el cliente, **solo puede pedir hasta 2 veces su sueldo mensual**
(nunca más del monto máximo del producto, S/ 50,000). Ejemplos: sueldo S/ 800 → hasta S/ 1,600;
sueldo S/ 5,000 → hasta S/ 10,000.

- Al crear la solicitud se valida con el sueldo **declarado** (`SolicitudValidator`).
- Antes de desembolsar, la pasarela lo vuelve a validar con el sueldo **sustentado** (neto de la boleta
  validada): requisito `TOPE_SEGUN_SUELDO`.
- La clase `PoliticaCredito` sigue admitiendo tramos (`0:2,1500:4,...`), pero la regla vigente es plana.

### Cuota mensual ≤ 1/3 del ingreso (`app.prestamo.cuota-max-fraccion-ingreso=0.3333`)
La **cuota estimada** no puede superar una fracción del ingreso declarado:
- **1/3 (0.3333)**: valor por defecto, el más prudente.
- **1/2 (0.5)**: alternativa más permisiva; se activa cambiando solo esa propiedad.

Dónde se aplica:
| Momento | Efecto |
|---|---|
| `GET /api/solicitudes/simular?monto=&plazo=&ingresoMensual=` | Devuelve `cuotaMaximaPermitida`, `dentroDelLimite` y un aviso; **no bloquea** (es una vista previa) |
| `POST /api/solicitudes` | Si la cuota excede el máximo responde **400 `CUOTA_SUPERA_INGRESO`** y no se guarda nada |
| Pantalla *Nueva solicitud* | Muestra el límite en tiempo real, tiñe la cuota de rojo y bloquea el envío |

Ejemplo (TEA 28.5 %, sueldo S/ 1,500, máximo S/ 499.95): S/ 3,000 en 3 meses → cuota S/ 1,042.53, **rechazada**;
S/ 3,000 en 12 meses → cuota S/ 285.63, aceptada. Se corrige reduciendo el monto o ampliando el plazo.
La regla es adicional a la regla R3 del motor de riesgo (ratio cuota/ingreso), que sigue puntuando el riesgo.

## 3. Funciones por rol
`GET /api/catalogos/roles` (público) y página `funciones.html`: qué puede y qué no puede hacer cada rol
(Cliente, Analista, Aprobador, Administrador y Sistema).

## 4. Declaración jurada
- El cliente la acepta al enviar la solicitud (`declaracionJurada: true`, obligatorio).
- Se guarda la versión del texto, la fecha y la IP en `solicitudes_prestamo`.
- Texto vigente: `GET /api/catalogos/declaracion-jurada`. PDF: `GET /api/solicitudes/{id}/declaracion-jurada`.

## 5. Decisiones automáticas
Al crear la solicitud el sistema ejecuta la evaluación de riesgo (usuario *Sistema Automático*):

| Resultado | Decisión |
|---|---|
| Riesgo **ALTO** | **Rechazo automático** (tiene prioridad) |
| Monto hasta S/ 500 **y** sueldo de S/ 1,500 o más, riesgo bajo o medio | **Aprobación automática** |
| Cualquier otro caso | Flujo normal: analista → comité / gerencia |

- Si el DNI no tiene reporte en la SBS o el Buró simulados, no se evalúa: queda PENDIENTE para el analista.
- La misma regla se aplica cuando el analista ejecuta la evaluación.
- La aprobación automática **no desembolsa**: la pasarela exige boleta y recibo validados, y que la boleta
  sustente al menos S/ 1,500. Por eso los documentos se pueden revisar con la solicitud APROBADA.
- Auditoría: `APROBACION_AUTOMATICA`, `RECHAZO_AUTOMATICO`, `EVALUACION_AUTOMATICA_OMITIDA`.

## 6. Registro con correo verificado
1. `POST /api/auth/registro` → valida los datos y envía el código al correo. Responde **202** con `registroId`.
   **No se guarda nada en la base de datos.**
2. `POST /api/auth/registro/verificar {registroId, codigo}` → con el código correcto se crean el usuario y
   el cliente y se devuelve la sesión iniciada (201).
3. `POST /api/auth/registro/reenviar {registroId}` → nuevo código (espera de 60 s).

El registro pendiente vive solo en memoria (15 min, contraseña ya cifrada con BCrypt, código como HMAC).
5 intentos fallidos lo eliminan. Si el correo no se puede enviar, no queda nada pendiente.

## Thymeleaf
Se eliminó del backend (dependencias, plantillas, controladores web y segunda cadena de seguridad).
El backend es solo API REST con JWT; la interfaz es el frontend HTML/JS.
