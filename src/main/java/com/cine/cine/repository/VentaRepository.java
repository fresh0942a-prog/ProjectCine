/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.cine.cine.repository;

/**
 *
 * @author barqu
 */
import com.cine.cine.domain.Empresa;
import com.cine.cine.domain.Usuario;
import com.cine.cine.domain.Venta;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VentaRepository extends JpaRepository<Venta, Integer> {

    public List<Venta> findByUsuarioOrderByFechaDesc(Usuario usuario);

    public Venta findByCodigoComprobante(String codigoComprobante);

    public List<Venta> findByFuncion_Pelicula_EmpresaAndFechaBetweenOrderByFechaDesc(Empresa empresa, LocalDateTime inicio, LocalDateTime fin);

    public List<Venta> findByFechaBetweenOrderByFechaDesc(LocalDateTime inicio, LocalDateTime fin);
}
