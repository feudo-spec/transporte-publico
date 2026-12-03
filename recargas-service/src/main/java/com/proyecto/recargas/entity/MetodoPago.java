package com.proyecto.recargas.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "metodo_pago")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MetodoPago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_metodo_pago")
    private Long id;

    @Column(name = "id_usuario", nullable = false)
    private UUID usuarioId;

    @Column(nullable = false, length = 20)
    private String tipo;

    // en las cuentas PayPal es el correo del pagador
    @Column(length = 120)
    private String alias;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "ultimos_4", length = 4)
    private String ultimos4;

    // id de la cuenta PayPal del pagador; nunca se manda al cliente
    @Column(name = "token_pasarela", nullable = false)
    private String tokenPasarela;

    @Column(nullable = false)
    private Boolean activo;

    @CreationTimestamp
    @Column(name = "fecha_creacion", updatable = false)
    private LocalDateTime fechaCreacion;
}
