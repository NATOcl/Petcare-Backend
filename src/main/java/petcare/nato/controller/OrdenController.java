package petcare.nato.controller;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import petcare.nato.dto.CrearOrdenRequest;
import petcare.nato.model.Cliente;
import petcare.nato.model.Orden;
import petcare.nato.repository.ClienteRepository;
import petcare.nato.service.OrdenService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/ordenes")
public class OrdenController {

    private final OrdenService service;
    private final ClienteRepository clienteRepo;

    public OrdenController(OrdenService service, ClienteRepository clienteRepo) {
        this.service = service;
        this.clienteRepo = clienteRepo;
    }

    private boolean esStaff(Authentication auth) {
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")
                        || a.getAuthority().equals("ROLE_VENDEDOR"));
    }

    private void validarPropietarioCliente(Long clienteId, Authentication auth) {
        if (esStaff(auth)) {
            return;
        }
        if (clienteId == null) {
            throw new AccessDeniedException("Debes indicar un cliente válido");
        }
        Cliente cliente = clienteRepo.findById(clienteId)
                .orElseThrow(() -> new AccessDeniedException("No tienes permisos sobre este cliente"));
        if (!auth.getName().equalsIgnoreCase(cliente.getEmail())) {
            throw new AccessDeniedException("No puedes acceder ni operar sobre órdenes de otro cliente");
        }
    }

    private void validarPropietarioOrden(Orden orden, Authentication auth) {
        if (esStaff(auth)) {
            return;
        }
        if (orden.getCliente() == null || !auth.getName().equalsIgnoreCase(orden.getCliente().getEmail())) {
            throw new AccessDeniedException("No puedes acceder ni modificar la orden de otro cliente");
        }
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR', 'CLIENTE')")
    @Operation(summary = "Listar órdenes (todas para staff, solo propias para cliente)")
    public List<Orden> listar(Authentication auth) {
        if (esStaff(auth)) {
            return service.listarTodas();
        }
        String email = auth.getName();
        return service.listarTodas().stream()
                .filter(o -> o.getCliente() != null && email.equalsIgnoreCase(o.getCliente().getEmail()))
                .toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR', 'CLIENTE')")
    @Operation(summary = "Obtener una orden por ID")
    public ResponseEntity<Orden> obtenerPorId(@PathVariable Long id, Authentication auth) {
        Orden orden = service.obtenerPorId(id);
        validarPropietarioOrden(orden, auth);
        return ResponseEntity.ok(orden);
    }

    @GetMapping("/cliente/{clienteId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR', 'CLIENTE')")
    @Operation(summary = "Listar órdenes de un cliente específico")
    public List<Orden> listarPorCliente(@PathVariable Long clienteId, Authentication auth) {
        validarPropietarioCliente(clienteId, auth);
        return service.listarPorCliente(clienteId);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CLIENTE', 'VENDEDOR')")
    @Operation(summary = "Crear una nueva orden calculando el total automáticamente")
    public ResponseEntity<Orden> crear(@Valid @RequestBody CrearOrdenRequest req, Authentication auth) {
        validarPropietarioCliente(req.getClienteId(), auth);
        Orden creada = service.crearOrden(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(creada);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CLIENTE', 'VENDEDOR')")
    @Operation(summary = "Editar una orden pendiente")
    public ResponseEntity<Orden> actualizar(@PathVariable Long id,
                                            @Valid @RequestBody CrearOrdenRequest req,
                                            Authentication auth) {
        Orden existente = service.obtenerPorId(id);
        validarPropietarioOrden(existente, auth);
        validarPropietarioCliente(req.getClienteId(), auth);
        return ResponseEntity.ok(service.actualizarOrden(id, req));
    }

    @PatchMapping("/{id}/pagar")
    @PreAuthorize("hasAnyRole('ADMIN', 'CLIENTE', 'VENDEDOR')")
    @Operation(summary = "Confirmar el pago de una orden pendiente")
    public ResponseEntity<Orden> pagar(@PathVariable Long id, Authentication auth) {
        Orden existente = service.obtenerPorId(id);
        validarPropietarioOrden(existente, auth);
        return ResponseEntity.ok(service.confirmarPago(id));
    }

    @PatchMapping("/{id}/cancelar")
    @PreAuthorize("hasAnyRole('ADMIN', 'CLIENTE', 'VENDEDOR')")
    @Operation(summary = "Cancelar una orden")
    public ResponseEntity<Orden> cancelar(@PathVariable Long id, Authentication auth) {
        Orden existente = service.obtenerPorId(id);
        validarPropietarioOrden(existente, auth);
        return ResponseEntity.ok(service.cancelarOrden(id));
    }
}