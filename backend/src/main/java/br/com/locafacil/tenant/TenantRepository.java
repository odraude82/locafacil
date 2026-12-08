package br.com.locafacil.tenant;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Toda consulta recebe o ownerId do locador autenticado: nunca buscar inquilino só pelo id.
 */
public interface TenantRepository extends JpaRepository<Tenant, Long> {

	Optional<Tenant> findByIdAndOwnerId(Long id, Long ownerId);

	List<Tenant> findAllByOwnerIdAndActiveOrderByNameAsc(Long ownerId, boolean active);

}
