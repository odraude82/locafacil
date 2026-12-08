package br.com.locafacil.tenant;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Toda consulta recebe o ownerId do locador autenticado: nunca buscar inquilino só pelo id.
 */
public interface TenantRepository extends JpaRepository<Tenant, Long> {

	Optional<Tenant> findByIdAndOwnerId(Long id, Long ownerId);

	List<Tenant> findAllByOwnerIdAndActiveOrderByNameAsc(Long ownerId, boolean active);

	/** Contrato ativo impede arquivar (spec 004, R-004.12). SQL nativo para não depender do pacote lease. */
	@Query(value = "select exists (select 1 from leases where tenant_id = :id and status = 'ACTIVE')",
			nativeQuery = true)
	boolean hasActiveLease(@Param("id") Long id);

}
