package com.proyecto.recargas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class RecargasServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(RecargasServiceApplication.class, args);
    }
}
