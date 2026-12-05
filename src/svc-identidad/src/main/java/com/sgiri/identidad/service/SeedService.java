package com.sgiri.identidad.service;

import com.sgiri.identidad.domain.Usuario;
import com.sgiri.identidad.repo.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SeedService implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedService.class);

    private final UsuarioRepository usuarios;

    @Value("${sgiri.seed-password:}")
    private String seedPassword;

    public SeedService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public void run(String... args) {
        if (usuarios.count() > 0) {
            return;
        }
        if (seedPassword == null || seedPassword.isBlank()) {
            log.warn("SEED_PASSWORD no está definida; no se crean usuarios de demostración");
            return;
        }
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);
        List<String[]> semilla = List.of(
                new String[]{"admin@sgiri.example", "Administrador SGIRI", "ADMINISTRADOR"},
                new String[]{"agente01@sgiri.example", "Agente de mesa de ayuda", "AGENTE"},
                new String[]{"tecnico01@sgiri.example", "Luis Vera", "TECNICO"});
        for (String[] fila : semilla) {
            Usuario usuario = new Usuario();
            usuario.setUsername(fila[0]);
            usuario.setFullName(fila[1]);
            usuario.setRole(fila[2]);
            usuario.setPasswordHash(encoder.encode(seedPassword));
            usuario.setActive(true);
            usuarios.save(usuario);
        }
        log.info("Usuarios de demostración creados");
    }
}
