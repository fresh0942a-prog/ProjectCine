/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cine.cine.domain;

/**
 *
 * @author barqu
 */
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;

@Data
public class CompraSesion implements Serializable {

    private Integer idFuncion;
    private Integer cantidad;
    private List<String> asientos = new ArrayList<>();
    private Map<Integer, Integer> snacks = new LinkedHashMap<>();
}