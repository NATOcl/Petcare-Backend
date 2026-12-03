package petcare.nato.controller;

import petcare.nato.dto.AuthResponse;
import petcare.nato.dto.LoginRequest;
import petcare.nato.dto.RefreshTokenRequest;
import petcare.nato.dto.RegisterRequest;
import petcare.nato.model.Usuario;
import petcare.nato.repository.UsuarioRepository;
import petcare.nato.security.JwtService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final UsuarioRepository repo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthController(UsuarioRepository repo, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.repo = repo;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> registrar(@Valid @RequestBody RegisterRequest req) {
        if (repo.findByEmail(req.getEmail()).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("El correo ya está registrado");
        }

        Usuario u = new Usuario();
        u.setEmail(req.getEmail());
        u.setPassword(passwordEncoder.encode(req.getPassword()));
        u.setRol("CLIENTE");

        repo.save(u);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/register-role")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> registrarConRol(@Valid @RequestBody RegisterRequest req, @RequestParam String rol) {
        if (repo.findByEmail(req.getEmail()).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("El correo ya está registrado");
        }

        String rolUpper = rol.toUpperCase();
        if (!List.of("ADMIN", "VENDEDOR", "CLIENTE").contains(rolUpper)) {
            return ResponseEntity.badRequest().body("Rol inválido. Use: ADMIN, VENDEDOR o CLIENTE");
        }

        Usuario u = new Usuario();
        u.setEmail(req.getEmail());
        u.setPassword(passwordEncoder.encode(req.getPassword()));
        u.setRol(rolUpper);

        repo.save(u);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest req) {
        return repo.findByEmail(req.getEmail())
                .filter(u -> passwordEncoder.matches(req.getPassword(), u.getPassword()))
                .map(u -> {
                    String accessToken = jwtService.generateAccessToken(u.getEmail(), u.getRol());
                    String refreshToken = jwtService.generateRefreshToken(u.getEmail(), u.getRol());
                    return ResponseEntity.ok(new AuthResponse(accessToken, refreshToken, u.getEmail(), u.getRol()));
                })
                .orElse(ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(
            @RequestBody(required = false) RefreshTokenRequest req,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        String refreshToken = null;
        if (req != null && req.getRefreshToken() != null && !req.getRefreshToken().isBlank()) {
            refreshToken = req.getRefreshToken();
        } else if (authHeader != null && authHeader.startsWith("Bearer ")) {
            refreshToken = authHeader.substring(7);
        }

        if (refreshToken == null || refreshToken.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Refresh token no proporcionado"));
        }

        try {
            if (!jwtService.isRefreshToken(refreshToken)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "El token enviado no es un refresh token válido"));
            }

            String email = jwtService.extractEmail(refreshToken);

            final String tokenParaValidar = refreshToken;
            return repo.findByEmail(email)
                    .filter(u -> jwtService.isRefreshTokenValid(tokenParaValidar, u.getEmail()))
                    .map(u -> {
                        String newAccessToken = jwtService.generateAccessToken(u.getEmail(), u.getRol());
                        String newRefreshToken = jwtService.generateRefreshToken(u.getEmail(), u.getRol());
                        return ResponseEntity.ok((Object) new AuthResponse(newAccessToken, newRefreshToken, u.getEmail(), u.getRol()));
                    })
                    .orElse(ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                            .body(Map.of("error", "Refresh token inválido o usuario no encontrado")));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Refresh token inválido o expirado"));
        }
    }
}