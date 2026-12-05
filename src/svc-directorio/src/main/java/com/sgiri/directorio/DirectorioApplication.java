package com.sgiri.directorio;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {"com.sgiri.directorio", "com.sgiri.comun"})
public class DirectorioApplication {

    public static void main(String[] args) {
        SpringApplication.run(DirectorioApplication.class, args);
    }
}
