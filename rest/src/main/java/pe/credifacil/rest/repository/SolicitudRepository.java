package pe.credifacil.rest.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.credifacil.rest.model.EstadoSolicitud;
import pe.credifacil.rest.model.Solicitud;

import java.util.Collection;
import java.util.List;

public interface SolicitudRepository extends JpaRepository<Solicitud, Long> {

    boolean existsByDniAndEstadoIn(String dni, Collection<EstadoSolicitud> estados);

    List<Solicitud> findByEstadoOrderByIdSolicitud(EstadoSolicitud estado, Pageable pagina);

    long countByEstado(EstadoSolicitud estado);
}
