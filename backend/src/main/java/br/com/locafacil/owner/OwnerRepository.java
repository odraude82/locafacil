package br.com.locafacil.owner;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OwnerRepository extends JpaRepository<Owner, Long> {

	Optional<Owner> findByEmail(String email);

	boolean existsByEmail(String email);

	/** Bloqueia a linha do locador até o fim da transação, para conferir limites sem corrida (R-011.5). */
	@Query(value = "select id from owners where id = :id for update", nativeQuery = true)
	Long lockById(@Param("id") Long id);

}
