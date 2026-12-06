package com.transporte.beneficios.controller;

import com.transporte.beneficios.dto.PaginaResponse;
import com.transporte.beneficios.dto.ResolucionRequest;
import com.transporte.beneficios.dto.SolicitudResponse;
import com.transporte.beneficios.service.SolicitudService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/beneficios/solicitudes")
public class SolicitudController {

    private final SolicitudService solicitudService;

    public SolicitudController(SolicitudService solicitudService) {
        this.solicitudService = solicitudService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public SolicitudResponse solicitar(@AuthenticationPrincipal Jwt jwt,
                                       @RequestParam Integer idTipoBeneficio,
                                       @RequestParam Long idTarjeta,
                                       @RequestPart("documento") MultipartFile documento) {
        return solicitudService.crear(TokenUtil.idUsuario(jwt), jwt.getTokenValue(), idTipoBeneficio, idTarjeta,
                documento);
    }

    @GetMapping("/mias")
    public List<SolicitudResponse> misSolicitudes(@AuthenticationPrincipal Jwt jwt) {
        return solicitudService.misSolicitudes(TokenUtil.idUsuario(jwt));
    }

    @GetMapping
    public PaginaResponse<SolicitudResponse> listar(@RequestParam(required = false) String estado,
                                                    @RequestParam(defaultValue = "0") int pagina,
                                                    @RequestParam(defaultValue = "20") int tamano) {
        return solicitudService.listar(estado, pagina, tamano);
    }

    @GetMapping("/{idSolicitud}")
    public SolicitudResponse obtener(@AuthenticationPrincipal Jwt jwt, @PathVariable Long idSolicitud) {
        return solicitudService.obtener(idSolicitud, TokenUtil.idUsuario(jwt), TokenUtil.esAdmin(jwt));
    }

    @GetMapping("/{idSolicitud}/documento")
    public ResponseEntity<Resource> documento(@AuthenticationPrincipal Jwt jwt, @PathVariable Long idSolicitud) {
        SolicitudService.Documento documento = solicitudService.documento(idSolicitud, TokenUtil.idUsuario(jwt),
                TokenUtil.esAdmin(jwt));
        return ResponseEntity.ok()
                .contentType(documento.tipo())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(documento.nombre()).build().toString())
                .body(documento.archivo());
    }

    @PutMapping("/{idSolicitud}/resolucion")
    public SolicitudResponse resolver(@AuthenticationPrincipal Jwt jwt, @PathVariable Long idSolicitud,
                                      @Valid @RequestBody ResolucionRequest request) {
        return solicitudService.resolver(idSolicitud, TokenUtil.idUsuario(jwt), jwt.getTokenValue(), request);
    }
}
