package com.sgiri.campo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {"com.sgiri.campo", "com.sgiri.comun"})
public class CampoApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampoApplication.class, args);
    }
}
