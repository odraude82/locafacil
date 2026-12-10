package br.com.locafacil.lease;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * Toda consulta recebe o ownerId do locador autenticado: nunca buscar contrato só pelo id.
 */
public interface LeaseRepository extends JpaRepository<Lease, Long> {

	@EntityGraph(attributePaths = { "property", "tenant", "document" })
	Optional<Lease> findByIdAndOwnerId(Long id, Long ownerId);

	@EntityGraph(attributePaths = { "property", "tenant", "document" })
	List<Lease> findAllByOwnerIdAndStatusOrderByStartDateDescIdDesc(Long ownerId, LeaseStatus status);

	@EntityGraph(attributePaths = { "property", "tenant" })
	List<Lease> findAllByOwnerIdAndIdIn(Long ownerId, Collection<Long> ids);

	boolean existsByPropertyIdAndStatus(Long propertyId, LeaseStatus status);

	@EntityGraph(attributePaths = { "property", "tenant" })
	Optional<Lease> findByPropertyIdAndStatus(Long propertyId, LeaseStatus status);

	/** Só para o job diário, que roda para todos os locadores (sem sessão). */
	@Query("select l.id from Lease l where l.status = :status order by l.id")
	List<Long> findIdsByStatus(LeaseStatus status);

}
