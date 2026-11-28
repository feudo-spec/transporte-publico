package com.transporte.beneficios;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BeneficiosServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(BeneficiosServiceApplication.class, args);
    }
}
