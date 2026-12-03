# Pasarela de pagos: validaciones de ubicación (Perú) y constancia de ingresos

Antes de desembolsar, la pasarela verifica 8 requisitos (`GET /api/solicitudes/{id}/validacion-desembolso`).
Si falta alguno, `POST /api/solicitudes/{id}/desembolso` responde **409 REQUISITOS_DESEMBOLSO** y se audita
`DESEMBOLSO_BLOQUEADO`.

| Requisito | Regla |
|---|---|
| UBICACION_PERU | Departamento entre los 25 del Perú (INEI) + provincia y distrito |
| DNI_PERU | 8 dígitos, no trivial |
| IDENTIDAD_VERIFICADA | Identidad **VERIFICADA** por el proveedor autorizado o manualmente por un analista (ver docs/verificacion.md) |
| TOPE_SEGUN_SUELDO | Monto dentro del tope según el neto de la boleta validada |
| CELULAR_PERU | 9 dígitos, empieza con 9 (+51) |
| CONSTANCIA_INGRESOS | Boleta de pago **VALIDADA** por el analista |
| DOMICILIO_RESPALDADO | Recibo de luz, agua o gas **VALIDADO** |
| CUENTA_PERU_PEN | CCI de 20 dígitos de una entidad de la lista del BCRP; moneda PEN |

La pasarela simulada además rechaza por sí misma un CCI inválido o una moneda distinta de PEN.

## Ubicación
- Registro y perfil exigen departamento (`@DepartamentoPeru`), provincia y distrito.
- Al revisar un recibo, si su dirección no menciona el distrito declarado se genera una alerta.
- Catálogo público: `GET /api/catalogos/peru` (departamentos y entidades CCI).

## Cuenta para el desembolso (CCI)
- `PUT /api/clientes/me/cuenta-desembolso {cci, declaraTitularidad}` — anotación `@CciPeru`.
- Estructura (BCRP): entidad (3) + oficina (3) + cuenta (12) + 2 dígitos de control.
- Entidades: "Lista de códigos de entidades" del BCRP (bancos, financieras, cajas, cooperativas).
- Los dígitos de control **no** se recalculan: el BCRP no publica la fórmula; en producción los confirma
  la Cámara de Compensación Electrónica (CCE) al procesar la transferencia.
- El CCI nunca se muestra completo: `002-***-********7890-**`.

## Constancia de ingresos verificados
- `GET /api/solicitudes/{id}/constancia-ingresos` → PDF. Solo si la boleta está VALIDADA (si no, 409).
- Incluye cliente, DNI enmascarado, ubicación, ingreso declarado, neto y periodo de la boleta, empleador,
  quién la validó y cuándo, huella SHA-256 del archivo original y un código de constancia `CI-XXXXXXXXXX`.
- La boleta original se ve con `GET /api/documentos/{id}/archivo`. Cada emisión queda en auditoría.

## Datos de prueba
Los clientes `@demo.com` reciben Lima / Lima / distrito de su dirección y un CCI ficticio (entidad 002) al
arrancar, para poder probar el desembolso. Los clientes reales registran los suyos.

## Cobro de cuotas: identidad bancaria de Crédito Ágil, QR de Yape y cuenta
Al pagar una cuota (*Mi préstamo → Pagar*), el cliente elige el medio y ve los datos de **Crédito Ágil**:

| Medio | Qué se muestra |
|---|---|
| **Yape** | QR de la cuota (monto y código de préstamo), celular y titular de Yape |
| **Tarjeta** | La cuenta de Crédito Ágil a la que cobra la pasarela |
| **Transferencia** | Titular, RUC, banco, N.° de cuenta y **CCI** (con botón para copiar) |

- Endpoints: `GET /api/pagos/identidad-bancaria` y `GET /api/cuotas/{id}/qr-yape` (PNG; el cliente solo puede pedir el de su cuota).
- El QR se genera con ZXing y codifica un **texto de referencia** ("CREDITO AGIL (SIMULADO) | Yape … | Monto S/ …").
  **No es un QR real de Yape**: Yape no publica su formato, y un lector solo mostrará ese texto.
- Los datos de Crédito Ágil (RUC, cuenta, CCI de la entidad 002, celular) son **ficticios**: ver
  `util/pago/IdentidadBancariaCreditoAgil.java`. El pago sigue siendo simulado: no se mueve dinero.
- El medio elegido queda registrado en el pago ("Yape (simulado)", "Tarjeta (simulada)", "Transferencia (simulada)").

## Experiencia de pago (frontend)
- El diálogo muestra el **resumen de la cuota** (N.°, vencimiento, monto, capital + interés), los tres medios y,
  según el medio, el QR con los pasos o los datos de la cuenta (con botón de copiar).
- El botón dice **«Ya pagué S/ …»** con Yape o transferencia y **«Pagar S/ …»** con tarjeta.
- Tras el cobro se muestra un **comprobante** (cuota, monto, medio, referencia copiable y fecha). Si la pasarela
  rechaza, se explica que la cuota sigue pendiente y que no se cobró nada.
- Un doble clic en «Pagar» abre un solo diálogo (antes abría dos).
- Pruebas: `PagoServiceTest` y `PasarelaPagosServiceTest` (backend) y `qa_func.py` (frontend).
