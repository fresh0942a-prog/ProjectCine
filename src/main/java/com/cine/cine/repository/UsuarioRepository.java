
package com.cine.cine.repository;

import com.cine.cine.domain.Usuario;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 *
 * @author barqu
 */
public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {

    public Usuario findByCorreoAndContrasenaAndActivoTrue(String correo, String contrasena);

    public boolean existsByCorreo(String correo);

    public Optional<Usuario> findByCorreo(String correo);
}