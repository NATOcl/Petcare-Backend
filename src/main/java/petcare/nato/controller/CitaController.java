package petcare.nato.controller;

import petcare.nato.model.Cita;
import petcare.nato.model.Mascota;
import petcare.nato.repository.CitaRepository;
import petcare.nato.repository.MascotaRepository;
import petcare.nato.service.CitaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/citas")
public class CitaController {

    private final CitaRepository repo;
    private final CitaService service;
    private final MascotaRepository mascotaRepo;

    public CitaController(CitaRepository repo, CitaService service, MascotaRepository mascotaRepo) {
        this.repo = repo;
        this.service = service;
        this.mascotaRepo = mascotaRepo;
    }

    private boolean esStaff(Authentication auth) {
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")
                        || a.getAuthority().equals("ROLE_VENDEDOR"));
    }

    private void validarPropietarioMascota(Long mascotaId, Authentication auth) {
        if (esStaff(auth)) {
            return;
        }
        if (mascotaId == null) {
            throw new AccessDeniedException("Debes indicar una mascota válida");
        }
        Mascota mascota = mascotaRepo.findById(mascotaId)
                .orElseThrow(() -> new AccessDeniedException("No tienes permisos sobre esta mascota"));
        if (mascota.getCliente() == null || !auth.getName().equalsIgnoreCase(mascota.getCliente().getEmail())) {
            throw new AccessDeniedException("No puedes gestionar citas de la mascota de otro cliente");
        }
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CLIENTE', 'VENDEDOR')")
    public List<Cita> listar(Authentication auth) {
        if (esStaff(auth)) {
            return repo.findAll();
        }
        String email = auth.getName();
        return repo.findAll().stream()
                .filter(c -> c.getMascota() != null
                        && c.getMascota().getCliente() != null
                        && email.equalsIgnoreCase(c.getMascota().getCliente().getEmail()))
                .toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CLIENTE', 'VENDEDOR')")
    public ResponseEntity<Cita> obtenerPorId(@PathVariable Long id, Authentication auth) {
        return repo.findById(id)
                .map(c -> {
                    Long mascotaId = (c.getMascota() != null) ? c.getMascota().getId() : null;
                    validarPropietarioMascota(mascotaId, auth);
                    return ResponseEntity.ok(c);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CLIENTE', 'VENDEDOR')")
    public ResponseEntity<Cita> crear(@Valid @RequestBody Cita req, Authentication auth) {
        Long mascotaId = (req.getMascota() != null) ? req.getMascota().getId() : null;
        validarPropietarioMascota(mascotaId, auth);
        Cita c = service.guardar(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(c);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CLIENTE', 'VENDEDOR')")
    public ResponseEntity<Cita> actualizar(@PathVariable Long id,
                                           @Valid @RequestBody Cita req,
                                           Authentication auth) {
        return repo.findById(id)
                .map(c -> {
                    Long mascotaActualId = (c.getMascota() != null) ? c.getMascota().getId() : null;
                    validarPropietarioMascota(mascotaActualId, auth);

                    if (req.getMascota() != null) {
                        validarPropietarioMascota(req.getMascota().getId(), auth);
                    }

                    c.setFechaHora(req.getFechaHora());
                    c.setMotivo(req.getMotivo());
                    c.setEstado(req.getEstado());
                    c.setMascota(req.getMascota());
                    c.setVeterinario(req.getVeterinario());
                    return ResponseEntity.ok(repo.save(c));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CLIENTE', 'VENDEDOR')")
    public ResponseEntity<Void> eliminar(@PathVariable Long id, Authentication auth) {
        return repo.findById(id)
                .map(c -> {
                    Long mascotaId = (c.getMascota() != null) ? c.getMascota().getId() : null;
                    validarPropietarioMascota(mascotaId, auth);
                    repo.delete(c);
                    return ResponseEntity.noContent().<Void>build();
                })
                .orElse(ResponseEntity.notFound().build());
    }
}