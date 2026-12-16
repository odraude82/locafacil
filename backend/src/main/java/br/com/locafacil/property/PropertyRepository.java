package br.com.locafacil.property;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Toda consulta recebe o ownerId do locador autenticado: nunca buscar imóvel só pelo id.
 */
public interface PropertyRepository extends JpaRepository<Property, Long> {

	Optional<Property> findByIdAndOwnerId(Long id, Long ownerId);

	List<Property> findAllByOwnerIdAndActiveOrderByIdAsc(Long ownerId, boolean active);

	long countByOwnerIdAndActiveTrue(Long ownerId);

	/** Contrato ativo impede arquivar (spec 004, R-004.12). SQL nativo para não depender do pacote lease. */
	@Query(value = "select exists (select 1 from leases where property_id = :id and status = 'ACTIVE')",
			nativeQuery = true)
	boolean hasActiveLease(@Param("id") Long id);

}
