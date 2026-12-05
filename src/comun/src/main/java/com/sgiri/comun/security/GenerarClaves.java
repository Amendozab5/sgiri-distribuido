package com.sgiri.comun.security;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

/**
 * Genera el par RSA en formato PEM. Se usa para las pruebas locales y como
 * alternativa al contenedor `claves` cuando no hay OpenSSL disponible.
 */
public final class GenerarClaves {

    private GenerarClaves() {
    }

    public static void main(String[] args) throws Exception {
        Path publico = Path.of(args.length > 0 ? args[0] : "/run/claves");
        Path privado = Path.of(args.length > 1 ? args[1] : publico.toString());
        Files.createDirectories(publico);
        Files.createDirectories(privado);

        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();

        escribir(privado.resolve("jwt_private.pem"), "PRIVATE KEY", pair.getPrivate().getEncoded());
        escribir(publico.resolve("jwt_public.pem"), "PUBLIC KEY", pair.getPublic().getEncoded());
        System.out.println("claves generadas en " + publico + " y " + privado);
    }

    private static void escribir(Path path, String tipo, byte[] der) throws IOException {
        String base64 = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der);
        Files.writeString(path, "-----BEGIN " + tipo + "-----\n" + base64 + "\n-----END " + tipo + "-----\n");
    }
}
