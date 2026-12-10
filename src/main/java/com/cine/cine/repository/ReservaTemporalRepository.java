/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.cine.cine.repository;

import com.cine.cine.domain.Funcion;
import com.cine.cine.domain.ReservaTemporal;
import com.cine.cine.domain.Usuario;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservaTemporalRepository extends JpaRepository<ReservaTemporal, Integer> {

    public List<ReservaTemporal> findByFuncionAndVenceAfter(Funcion funcion, LocalDateTime fecha);

    public List<ReservaTemporal> findByUsuarioAndFuncion(Usuario usuario, Funcion funcion);

    public void deleteByUsuarioAndFuncion(Usuario usuario, Funcion funcion);

    public void deleteByVenceBefore(LocalDateTime fecha);

    public long countByFuncion(Funcion funcion);

    public List<ReservaTemporal> findByFuncion(Funcion funcion);
}