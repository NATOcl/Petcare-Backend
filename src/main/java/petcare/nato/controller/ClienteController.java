package petcare.nato.controller;

import petcare.nato.model.Cliente;
import petcare.nato.repository.ClienteRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/clientes")
public class ClienteController {

    private final ClienteRepository repo;

    public ClienteController(ClienteRepository repo) {
        this.repo = repo;
    }

    private boolean esStaff(Authentication auth) {
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")
                        || a.getAuthority().equals("ROLE_VENDEDOR"));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR', 'CLIENTE')")
    public List<Cliente> listar(Authentication auth) {
        if (esStaff(auth)) {
            return repo.findAll();
        }
        String email = auth.getName();
        return repo.findAll().stream()
                .filter(c -> email.equalsIgnoreCase(c.getEmail()))
                .toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR', 'CLIENTE')")
    public ResponseEntity<Cliente> obtenerPorId(@PathVariable Long id, Authentication auth) {
        return repo.findById(id)
                .map(c -> {
                    if (!esStaff(auth) && !auth.getName().equalsIgnoreCase(c.getEmail())) {
                        throw new AccessDeniedException("No puedes consultar los datos de otro cliente");
                    }
                    return ResponseEntity.ok(c);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<Cliente> crear(@Valid @RequestBody Cliente req) {
        Cliente c = repo.save(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(c);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR', 'CLIENTE')")
    public ResponseEntity<Cliente> actualizar(@PathVariable Long id,
                                              @Valid @RequestBody Cliente req,
                                              Authentication auth) {
        return repo.findById(id)
                .map(c -> {
                    if (!esStaff(auth) && !auth.getName().equalsIgnoreCase(c.getEmail())) {
                        throw new AccessDeniedException("No puedes modificar los datos de otro cliente");
                    }
                    c.setNombre(req.getNombre());
                    c.setApellido(req.getApellido());
                    c.setRut(req.getRut());
                    c.setTelefono(req.getTelefono());
                    if (esStaff(auth)) {
                        c.setEmail(req.getEmail());
                    }
                    c.setDireccion(req.getDireccion());
                    return ResponseEntity.ok(repo.save(c));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        if (!repo.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        repo.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}