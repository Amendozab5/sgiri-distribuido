package com.sgiri.identidad.service;

import com.sgiri.comun.security.JwtService;
import com.sgiri.comun.web.ProblemException;
import com.sgiri.identidad.domain.RefreshToken;
import com.sgiri.identidad.domain.ResetToken;
import com.sgiri.identidad.domain.Usuario;
import com.sgiri.identidad.repo.RefreshTokenRepository;
import com.sgiri.identidad.repo.ResetTokenRepository;
import com.sgiri.identidad.repo.UsuarioRepository;
import com.sgiri.identidad.web.AuthDtos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<String, List<String>> PERMISOS = Map.of(
            "ADMINISTRADOR", List.of("tickets:read", "tickets:write", "admin:users", "admin:audit"),
            "SUPERVISOR", List.of("tickets:read", "tickets:write", "reports:read"),
            "AGENTE", List.of("tickets:read", "tickets:write"),
            "TECNICO", List.of("tickets:read", "tickets:update_own"),
            "CLIENTE", List.of("tickets:read_own"));

    private final UsuarioRepository usuarios;
    private final RefreshTokenRepository refreshTokens;
    private final ResetTokenRepository resetTokens;
    private final JwtService jwt;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);

    @Value("${sgiri.refresh-ttl-seconds:604800}")
    private long refreshTtlSeconds;

    public AuthService(UsuarioRepository usuarios, RefreshTokenRepository refreshTokens,
                       ResetTokenRepository resetTokens, JwtService jwt) {
        this.usuarios = usuarios;
        this.refreshTokens = refreshTokens;
        this.resetTokens = resetTokens;
        this.jwt = jwt;
    }

    @Transactional
    public AuthDtos.TokenPair login(AuthDtos.LoginRequest request) {
        Usuario usuario = usuarios.findByUsername(request.username())
                .orElseThrow(() -> new ProblemException(401, "INVALID_CREDENTIALS",
                        "Credenciales inválidas", "Usuario o contraseña incorrectos."));
        if (!usuario.isActive() || !encoder.matches(request.password(), usuario.getPasswordHash())) {
            throw new ProblemException(401, "INVALID_CREDENTIALS",
                    "Credenciales inválidas", "Usuario o contraseña incorrectos.");
        }
        return emitir(usuario);
    }

    @Transactional
    public AuthDtos.TokenPair refresh(AuthDtos.RefreshRequest request) {
        if (request == null || request.refreshToken() == null || request.refreshToken().isBlank()) {
            throw new ProblemException(401, "REFRESH_TOKEN_INVALID",
                    "Sesión inválida", "Falta el refresh token.");
        }
        RefreshToken registro = refreshTokens.findByTokenHashAndRevokedFalse(sha256(request.refreshToken()))
                .orElseThrow(() -> new ProblemException(401, "REFRESH_TOKEN_INVALID",
                        "Sesión inválida", "El refresh token no existe o fue revocado."));
        if (registro.getExpiresAt().isBefore(Instant.now())) {
            registro.setRevoked(true);
            refreshTokens.save(registro);
            throw new ProblemException(401, "REFRESH_TOKEN_INVALID",
                    "Sesión expirada", "Vuelva a iniciar sesión.");
        }
        registro.setRevoked(true);
        refreshTokens.save(registro);
        Usuario usuario = usuarios.findById(registro.getUserId())
                .filter(Usuario::isActive)
                .orElseThrow(() -> new ProblemException(401, "REFRESH_TOKEN_INVALID",
                        "Sesión inválida", "El usuario ya no está activo."));
        return emitir(usuario);
    }

    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return;
        }
        refreshTokens.findByTokenHashAndRevokedFalse(sha256(refreshToken)).ifPresent(registro -> {
            registro.setRevoked(true);
            refreshTokens.save(registro);
        });
    }

    @Transactional(readOnly = true)
    public AuthDtos.UserResponse me(String id) {
        Usuario usuario = usuarios.findById(id)
                .orElseThrow(() -> new ProblemException(404, "RESOURCE_NOT_FOUND",
                        "Usuario no encontrado", "La cuenta ya no existe."));
        return new AuthDtos.UserResponse(usuario.getId(), usuario.getUsername(), usuario.getFullName(),
                usuario.getRole(), usuario.isActive(), PERMISOS.getOrDefault(usuario.getRole(), List.of()));
    }

    @Transactional
    public void forgot(String email) {
        usuarios.findByUsername(email).ifPresent(usuario -> {
            String token = randomToken();
            ResetToken registro = new ResetToken();
            registro.setUserId(usuario.getId());
            registro.setTokenHash(sha256(token));
            registro.setExpiresAt(Instant.now().plusSeconds(1800));
            resetTokens.save(registro);
            log.info("Token de recuperación para {}: {}", email, token);
        });
    }

    @Transactional
    public void reset(String token, String newPassword) {
        ResetToken registro = resetTokens.findByTokenHashAndUsedFalse(sha256(token))
                .orElseThrow(() -> new ProblemException(401, "TOKEN_INVALID",
                        "Token inválido", "El enlace no existe o ya se usó."));
        if (registro.getExpiresAt().isBefore(Instant.now())) {
            throw new ProblemException(401, "TOKEN_EXPIRED",
                    "Token expirado", "Solicite un enlace nuevo.");
        }
        Usuario usuario = usuarios.findById(registro.getUserId())
                .orElseThrow(() -> new ProblemException(404, "RESOURCE_NOT_FOUND",
                        "Usuario no encontrado", "La cuenta ya no existe."));
        usuario.setPasswordHash(encoder.encode(newPassword));
        usuarios.save(usuario);
        registro.setUsed(true);
        resetTokens.save(registro);
        refreshTokens.findByUserIdAndRevokedFalse(usuario.getId()).forEach(actual -> {
            actual.setRevoked(true);
            refreshTokens.save(actual);
        });
    }

    private AuthDtos.TokenPair emitir(Usuario usuario) {
        String access = jwt.createAccessToken(usuario.getId(), usuario.getRole(), usuario.getFullName());
        String refresh = randomToken();
        RefreshToken registro = new RefreshToken();
        registro.setUserId(usuario.getId());
        registro.setTokenHash(sha256(refresh));
        registro.setExpiresAt(Instant.now().plusSeconds(refreshTtlSeconds));
        refreshTokens.save(registro);
        return new AuthDtos.TokenPair(access, refresh, "Bearer", jwt.accessTtlSeconds(), refreshTtlSeconds);
    }

    private static String randomToken() {
        byte[] bytes = new byte[48];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exc) {
            throw new IllegalStateException("No se pudo calcular SHA-256", exc);
        }
    }
}
