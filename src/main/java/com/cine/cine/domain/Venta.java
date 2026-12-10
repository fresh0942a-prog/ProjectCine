package com.cine.cine.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@Entity
@Table(name = "venta")
public class Venta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idVenta;
    private LocalDateTime fecha;
    private Double totalEntradas;
    private Double totalSnacks;
    private Double total;
    @Enumerated(EnumType.STRING) // Mapea el enum de Java al campo de SQL como un String
    private EstadoVenta estado;
    private String metodoPago;
    private String referenciaPago;
    private String codigoComprobante;
    private String asientos;

    @ManyToOne
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;

    @ManyToOne
    @JoinColumn(name = "id_funcion")
    private Funcion funcion;
}