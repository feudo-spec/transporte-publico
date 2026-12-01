package com.proyecto.tarjetas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TarjetasServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TarjetasServiceApplication.class, args);
    }
}
