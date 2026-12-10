package com.cine.cine.repository;

import com.cine.cine.domain.DetalleVenta;
import com.cine.cine.domain.Funcion;
import com.cine.cine.domain.Usuario;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;


public interface DetalleVentaRepository extends JpaRepository<DetalleVenta, Integer> {

    public DetalleVenta findTopByOrderByIdVentaDesc();

    public long countByFuncionAndAsientoIsNotNull(Funcion funcion);

    public List<DetalleVenta> findByFuncionAndAsientoIsNotNull(Funcion funcion);

    public List<DetalleVenta> findByIdVentaAndUsuarioAndAsientoIsNotNull(Integer idVenta, Usuario usuario);
}