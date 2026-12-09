package br.com.locafacil.charge;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Parcela avulsa: sempre por id e ownerId. Listas por contrato: a posse do contrato é verificada antes.
 */
public interface ChargeRepository extends JpaRepository<Charge, Long> {

	List<Charge> findAllByLeaseIdOrderByDueDateAscIdAsc(Long leaseId);

	Optional<Charge> findByIdAndOwnerId(Long id, Long ownerId);

}
