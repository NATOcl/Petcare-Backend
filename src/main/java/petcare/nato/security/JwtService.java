package petcare.nato.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Service
public class JwtService {

    private static final String TOKEN_TYPE_CLAIM = "token_type";
    private static final String TOKEN_TYPE_ACCESS = "access";
    private static final String TOKEN_TYPE_REFRESH = "refresh";

    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${jwt.expiration:1800000}")
    private long jwtExpiration;

    @Value("${jwt.refresh-expiration:604800000}")
    private long refreshExpiration;

    private Key getSigningKey() {
        return Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(String email, String rol) {
        return generateAccessToken(email, rol);
    }

    public String generateAccessToken(String email, String rol) {
        return buildToken(email, rol, TOKEN_TYPE_ACCESS, jwtExpiration);
    }

    public String generateRefreshToken(String email, String rol) {
        return buildToken(email, rol, TOKEN_TYPE_REFRESH, refreshExpiration);
    }

    private String buildToken(String email, String rol, String tokenType, long expiration) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("rol", rol);
        claims.put(TOKEN_TYPE_CLAIM, tokenType);

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(email)
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    public Claims extractAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    public String extractUsername(String token) {
        return extractEmail(token);
    }

    public String extractEmail(String token) {
        return extractAllClaims(token).getSubject();
    }

    public String extractRol(String token) {
        return extractAllClaims(token).get("rol", String.class);
    }

    public String extractTokenType(String token) {
        return extractAllClaims(token).get(TOKEN_TYPE_CLAIM, String.class);
    }

    public boolean isAccessToken(String token) {
        return TOKEN_TYPE_ACCESS.equals(extractTokenType(token));
    }

    public boolean isRefreshToken(String token) {
        return TOKEN_TYPE_REFRESH.equals(extractTokenType(token));
    }

    public boolean isTokenValid(String token, String email) {
        final String tokenEmail = extractEmail(token);
        Date expiration = extractAllClaims(token).getExpiration();
        return (tokenEmail.equals(email) && !expiration.before(new Date()));
    }

    public boolean isAccessTokenValid(String token, String email) {
        return isAccessToken(token) && isTokenValid(token, email);
    }

    public boolean isRefreshTokenValid(String token, String email) {
        return isRefreshToken(token) && isTokenValid(token, email);
    }
}