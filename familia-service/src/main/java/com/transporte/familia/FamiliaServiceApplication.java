package com.transporte.familia;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class FamiliaServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FamiliaServiceApplication.class, args);
    }
}
