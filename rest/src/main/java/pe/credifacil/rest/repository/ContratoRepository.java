package pe.credifacil.rest.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.credifacil.rest.model.Contrato;

public interface ContratoRepository extends JpaRepository<Contrato, String> { }
