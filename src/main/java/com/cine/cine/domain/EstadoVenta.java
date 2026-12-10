package com.cine.cine.domain;

public enum EstadoVenta {
    PAGADA("Pagada"),
    CANCELADA("Cancelada"),
    RECHAZADA("Rechazada");

    private final String valorBD;

    EstadoVenta(String valorBD) {
        this.valorBD = valorBD;
    }

    public String getValorBD() {
        return valorBD;
    }
}