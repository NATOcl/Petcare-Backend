package petcare.nato.controller;

import petcare.nato.model.Cliente;
import petcare.nato.model.Mascota;
import petcare.nato.repository.ClienteRepository;
import petcare.nato.repository.MascotaRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/mascotas")
public class MascotaController {

    private final MascotaRepository repo;
    private final ClienteRepository clienteRepo;

    public MascotaController(MascotaRepository repo, ClienteRepository clienteRepo) {
        this.repo = repo;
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
            throw new AccessDeniedException("No puedes acceder ni modificar mascotas de otro cliente");
        }
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR', 'CLIENTE')")
    public List<Mascota> listar(Authentication auth) {
        if (esStaff(auth)) {
            return repo.findAll();
        }
        String email = auth.getName();
        return repo.findAll().stream()
                .filter(m -> m.getCliente() != null && email.equalsIgnoreCase(m.getCliente().getEmail()))
                .toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR', 'CLIENTE')")
    public ResponseEntity<Mascota> obtenerPorId(@PathVariable Long id, Authentication auth) {
        return repo.findById(id)
                .map(m -> {
                    Long clienteId = (m.getCliente() != null) ? m.getCliente().getId() : null;
                    validarPropietarioCliente(clienteId, auth);
                    return ResponseEntity.ok(m);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/cliente/{clienteId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR', 'CLIENTE')")
    public List<Mascota> listarPorCliente(@PathVariable Long clienteId, Authentication auth) {
        validarPropietarioCliente(clienteId, auth);
        return repo.findByClienteId(clienteId);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR', 'CLIENTE')")
    public ResponseEntity<Mascota> crear(@Valid @RequestBody Mascota req, Authentication auth) {
        Long clienteId = (req.getCliente() != null) ? req.getCliente().getId() : null;
        validarPropietarioCliente(clienteId, auth);
        Mascota m = repo.save(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(m);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR', 'CLIENTE')")
    public ResponseEntity<Mascota> actualizar(@PathVariable Long id,
                                              @Valid @RequestBody Mascota req,
                                              Authentication auth) {
        return repo.findById(id)
                .map(m -> {
                    Long propietarioActualId = (m.getCliente() != null) ? m.getCliente().getId() : null;
                    validarPropietarioCliente(propietarioActualId, auth);

                    if (req.getCliente() != null) {
                        validarPropietarioCliente(req.getCliente().getId(), auth);
                    }

                    m.setNombre(req.getNombre());
                    m.setEspecie(req.getEspecie());
                    m.setRaza(req.getRaza());
                    m.setFechaNacimiento(req.getFechaNacimiento());
                    m.setPeso(req.getPeso());
                    m.setNumeroMicrochip(req.getNumeroMicrochip());
                    m.setCliente(req.getCliente());
                    return ResponseEntity.ok(repo.save(m));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR', 'CLIENTE')")
    public ResponseEntity<Void> eliminar(@PathVariable Long id, Authentication auth) {
        return repo.findById(id)
                .map(m -> {
                    Long propietarioId = (m.getCliente() != null) ? m.getCliente().getId() : null;
                    validarPropietarioCliente(propietarioId, auth);
                    repo.delete(m);
                    return ResponseEntity.noContent().<Void>build();
                })
                .orElse(ResponseEntity.notFound().build());
    }
}