package pe.credifacil.rest.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.credifacil.rest.model.Notificacion;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> { }
