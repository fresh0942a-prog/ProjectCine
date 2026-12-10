/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cine.cine.domain;

/**
 *
 * @author barqu
 */
import lombok.Data;

@Data
public class DatosPago {

    private String metodoPago;
    private String nombreTarjeta;
    private String numeroTarjeta;
    private String vencimiento;
    private String cvv;
    private String telefono;
    private String referencia;

    // Numero que decide si el pago se aprueba: la tarjeta (sin espacios) o el telefono de SINPE
    public String getNumero() {
        if ("TARJETA".equals(metodoPago)) {
            return numeroTarjeta.replace(" ", "");
        }
        return telefono;
    }
}
