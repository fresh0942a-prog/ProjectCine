package com.cine.cine.domain;

public enum EstadoVenta {
    Reservada("Reservada"),
    Pagada("Pagada");

    private final String valorBD;

    EstadoVenta(String valorBD) {
        this.valorBD = valorBD;
    }

    public String getValorBD() {
        return valorBD;
    }
}