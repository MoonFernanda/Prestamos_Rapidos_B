package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.IdentidadBancariaDto;
import com.proyecto.prestamos.util.pago.GeneradorQr;
import com.proyecto.prestamos.util.pago.IdentidadBancariaCreditoAgil;
import com.proyecto.prestamos.util.peru.CciPeru;
import com.proyecto.prestamos.dto.PagoDto;
import com.proyecto.prestamos.dto.PagoRequest;
import com.proyecto.prestamos.entity.Cliente;
import com.proyecto.prestamos.entity.Cuota;
import com.proyecto.prestamos.entity.Pago;
import com.proyecto.prestamos.entity.Prestamo;
import com.proyecto.prestamos.entity.Rol;
import com.proyecto.prestamos.entity.enums.EstadoCuota;
import com.proyecto.prestamos.entity.enums.EstadoPago;
import com.proyecto.prestamos.entity.enums.EstadoPrestamo;
import com.proyecto.prestamos.exception.AccesoDenegadoException;
import com.proyecto.prestamos.exception.ConflictoException;
import com.proyecto.prestamos.exception.RecursoNoEncontradoException;
import com.proyecto.prestamos.repository.CuotaRepository;
import com.proyecto.prestamos.repository.PagoRepository;
import com.proyecto.prestamos.security.UsuarioActual;
import com.proyecto.prestamos.service.PasarelaPagosService.ResultadoPasarela;
import com.proyecto.prestamos.util.Codigos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** Pago de cuotas vía pasarela simulada (RF19, RF21). */
@Service
@RequiredArgsConstructor
public class PagoService {

    private final CuotaRepository cuotaRepository;
    private final PagoRepository pagoRepository;
    private final ClienteService clienteService;
    private final PasarelaPagosService pasarela;
    private final AuditoriaService auditoria;
    private final DtoMapper mapper;
    private final UsuarioActual usuarioActual;

    @Transactional
    public PagoDto pagarCuota(Long cuotaId, PagoRequest request) {
        Cuota cuota = obtenerCuotaPropia(cuotaId);
        Prestamo prestamo = cuota.getPrestamo();

        if (prestamo.getEstado() != EstadoPrestamo.VIGENTE) {
            throw new ConflictoException("PRESTAMO_NO_VIGENTE", "El préstamo no está vigente");
        }
        // RF21: una cuota pagada no puede volver a pagarse (409)
        if (cuota.getEstado() == EstadoCuota.PAGADA || pagoRepository.existsByCuotaIdAndEstado(cuotaId, EstadoPago.EXITOSO)) {
            throw new ConflictoException("CUOTA_YA_PAGADA", "La cuota ya fue pagada y no puede procesarse nuevamente");
        }
        Cuota siguiente = cuotaRepository
                .findFirstByPrestamoIdAndEstadoNotOrderByNumeroAsc(prestamo.getId(), EstadoCuota.PAGADA)
                .orElseThrow(() -> new ConflictoException("SIN_CUOTAS_PENDIENTES", "No hay cuotas pendientes"));
        if (!siguiente.getId().equals(cuota.getId())) {
            throw new ConflictoException("CUOTA_FUERA_DE_ORDEN",
                    "Debe pagar primero la cuota N° " + siguiente.getNumero());
        }

        ResultadoPasarela r = pasarela.procesarCobro(cuota.getMontoCuota());

        Pago pago = new Pago();
        pago.setCuota(cuota);
        pago.setMonto(cuota.getMontoCuota());
        pago.setEstado(r.exitoso() ? EstadoPago.EXITOSO : EstadoPago.FALLIDO);
        pago.setReferenciaExterna(r.referencia());
        pago.setMedioPago(request != null && request.medioPago() != null && !request.medioPago().isBlank()
                ? request.medioPago().trim() : "Tarjeta simulada");
        pago.setRegistradoPor(usuarioActual.usuario());
        pago = pagoRepository.save(pago);

        String codigoPrestamo = Codigos.prestamo(prestamo.getId(), prestamo.getFechaCreacion());
        if (r.exitoso()) {
            cuota.setEstado(EstadoCuota.PAGADA);
            cuota.setFechaPago(LocalDateTime.now());
            cuotaRepository.saveAndFlush(cuota);
            auditoria.registrar("PAGO_CUOTA", "Pago", pago.getId(),
                    "Pago de cuota N° " + cuota.getNumero() + " de " + codigoPrestamo + " ref. " + r.referencia());
            if (cuotaRepository.countByPrestamoIdAndEstadoNot(prestamo.getId(), EstadoCuota.PAGADA) == 0) {
                prestamo.setEstado(EstadoPrestamo.CANCELADO);
                auditoria.registrar("PRESTAMO_CANCELADO", "Prestamo", prestamo.getId(),
                        codigoPrestamo + " cancelado en su totalidad");
            }
        } else {
            auditoria.registrar("PAGO_FALLIDO", "Pago", pago.getId(),
                    "PASARELA_FALLIDA en cuota N° " + cuota.getNumero() + " de " + codigoPrestamo);
        }
        return mapper.pago(pago, r.mensaje());
    }

    /** Identidad bancaria de Crédito Ágil para pagar por Yape o transferencia/tarjeta (datos ficticios). */
    public IdentidadBancariaDto identidadBancaria() {
        return new IdentidadBancariaDto(IdentidadBancariaCreditoAgil.RAZON_SOCIAL, IdentidadBancariaCreditoAgil.RUC,
                CciPeru.entidad(IdentidadBancariaCreditoAgil.CCI).orElse("—"), IdentidadBancariaCreditoAgil.NUMERO_CUENTA,
                IdentidadBancariaCreditoAgil.CCI, IdentidadBancariaCreditoAgil.YAPE_CELULAR, IdentidadBancariaCreditoAgil.YAPE_TITULAR,
                "Datos ficticios para fines académicos. Esta pasarela es simulada: no se procesan pagos reales.");
    }

    /**
     * QR de referencia (PNG) con el monto y el código de la cuota, para pagar por Yape.
     * SIMULADO: no sigue el protocolo real de Yape; un lector de QR solo mostrará el texto codificado.
     */
    @Transactional(readOnly = true)
    public byte[] qrYape(Long cuotaId) {
        Cuota cuota = obtenerCuotaPropia(cuotaId);
        String codigoPrestamo = Codigos.prestamo(cuota.getPrestamo().getId(), cuota.getPrestamo().getFechaCreacion());
        String texto = "CREDITO AGIL (SIMULADO) | Yape " + IdentidadBancariaCreditoAgil.YAPE_CELULAR
                + " | " + IdentidadBancariaCreditoAgil.YAPE_TITULAR
                + " | Monto S/ " + cuota.getMontoCuota()
                + " | Cuota N. " + cuota.getNumero() + " de " + codigoPrestamo;
        return GeneradorQr.generarPng(texto, 300);
    }

    /** Busca la cuota y, si quien pide es el cliente, verifica que sea la suya. */
    private Cuota obtenerCuotaPropia(Long cuotaId) {
        Cuota cuota = cuotaRepository.findById(cuotaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("CUOTA_NO_ENCONTRADA",
                        "No existe la cuota con id " + cuotaId));
        if (usuarioActual.tieneRol(Rol.CLIENTE) && !cuota.getPrestamo().getSolicitud().getCliente().getUsuario()
                .getEmail().equalsIgnoreCase(usuarioActual.email())) {
            throw new AccesoDenegadoException("La cuota no pertenece al cliente autenticado");
        }
        return cuota;
    }

    /** Cliente: sus pagos (RF22). Administrador: todos. */
    @Transactional(readOnly = true)
    public List<PagoDto> listar() {
        List<Pago> pagos;
        if (usuarioActual.tieneRol(Rol.CLIENTE)) {
            Cliente c = clienteService.clienteActual();
            pagos = pagoRepository.findByCuotaPrestamoSolicitudClienteIdOrderByFechaPagoDesc(c.getId());
        } else {
            pagos = pagoRepository.findAllByOrderByFechaPagoDesc();
        }
        return pagos.stream().map(p -> mapper.pago(p, null)).toList();
    }
}
