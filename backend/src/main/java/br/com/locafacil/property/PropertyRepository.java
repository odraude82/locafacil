package br.com.locafacil.property;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Toda consulta recebe o ownerId do locador autenticado: nunca buscar imóvel só pelo id.
 */
public interface PropertyRepository extends JpaRepository<Property, Long> {

	Optional<Property> findByIdAndOwnerId(Long id, Long ownerId);

	List<Property> findAllByOwnerIdAndActiveOrderByIdAsc(Long ownerId, boolean active);

}
