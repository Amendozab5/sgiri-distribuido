package com.sgiri.comun.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

/** Emite y verifica JWT RS256 con las claves generadas por el servicio `claves`. */
@Component
public class JwtService {

    @Value("${jwt.private-key-path:/run/privadas/jwt_private.pem}")
    private String privateKeyPath;

    @Value("${jwt.public-key-path:/run/claves/jwt_public.pem}")
    private String publicKeyPath;

    @Value("${jwt.issuer:sgiri-identidad}")
    private String issuer;

    @Value("${jwt.audience:sgiri-api}")
    private String audience;

    @Value("${jwt.access-ttl-seconds:900}")
    private long accessTtlSeconds;

    private PrivateKey privateKey;
    private PublicKey publicKey;

    @PostConstruct
    void cargarClaves() throws Exception {
        // La clave pública se necesita siempre; la privada solo en identidad.
        this.publicKey = leerPublica(publicKeyPath);
    }

    public long accessTtlSeconds() {
        return accessTtlSeconds;
    }

    public String createAccessToken(String subject, String role, String name) {
        if (privateKey == null) {
            synchronized (this) {
                if (privateKey == null) {
                    try {
                        privateKey = leerPrivada(privateKeyPath);
                    } catch (Exception exc) {
                        throw new IllegalStateException("No se pudo leer la clave privada JWT", exc);
                    }
                }
            }
        }
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject(subject)
                .setIssuer(issuer)
                .setAudience(audience)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(accessTtlSeconds)))
                .claim("role", role)
                .claim("name", name == null ? "" : name)
                .setId(UUID.randomUUID().toString())
                .signWith(privateKey, SignatureAlgorithm.RS256)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(publicKey)
                .requireIssuer(issuer)
                .requireAudience(audience)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    private static PrivateKey leerPrivada(String path) throws Exception {
        byte[] der = pem(path);
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    private static PublicKey leerPublica(String path) throws Exception {
        byte[] der = pem(path);
        return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
    }

    private static byte[] pem(String path) throws IOException {
        String contenido = Files.readString(Path.of(path));
        contenido = contenido
                .replaceAll("-----BEGIN [A-Z ]+-----", "")
                .replaceAll("-----END [A-Z ]+-----", "")
                .replaceAll("\\s", "");
        return Base64.getDecoder().decode(contenido);
    }
}
