package com.cine.cine.repository;

import com.cine.cine.domain.Funcion;
import com.cine.cine.domain.ReservaTemporal;
import com.cine.cine.domain.Usuario;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservaTemporalRepository extends JpaRepository<ReservaTemporal, Integer> {

    public long countByFuncion(Funcion funcion);

    public List<ReservaTemporal> findByFuncion(Funcion funcion);

    public List<ReservaTemporal> findByFuncionAndUsuario(Funcion funcion, Usuario usuario);

    public void deleteByFuncionAndUsuario(Funcion funcion, Usuario usuario);

    public void deleteByVenceBefore(LocalDateTime fecha);
}