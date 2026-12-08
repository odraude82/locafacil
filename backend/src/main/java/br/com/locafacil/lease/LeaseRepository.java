package br.com.locafacil.lease;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Toda consulta recebe o ownerId do locador autenticado: nunca buscar contrato só pelo id.
 */
public interface LeaseRepository extends JpaRepository<Lease, Long> {

	@EntityGraph(attributePaths = { "property", "tenant" })
	Optional<Lease> findByIdAndOwnerId(Long id, Long ownerId);

	@EntityGraph(attributePaths = { "property", "tenant" })
	List<Lease> findAllByOwnerIdAndStatusOrderByStartDateDescIdDesc(Long ownerId, LeaseStatus status);

	boolean existsByPropertyIdAndStatus(Long propertyId, LeaseStatus status);

}
