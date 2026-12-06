package com.transporte.beneficios.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class VencimientoJob {

    private final AsignadoService asignadoService;

    public VencimientoJob(AsignadoService asignadoService) {
        this.asignadoService = asignadoService;
    }

    @Scheduled(cron = "${beneficios.vencimiento-cron}", zone = "${beneficios.zona-horaria}")
    public void vencer() {
        asignadoService.vencerExpirados();
    }
}
