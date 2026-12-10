package br.com.locafacil.charge;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Parcela avulsa: sempre por id e ownerId. Listas por contrato: a posse do contrato é verificada antes.
 */
public interface ChargeRepository extends JpaRepository<Charge, Long> {

	List<Charge> findAllByLeaseIdOrderByDueDateAscIdAsc(Long leaseId);

	Optional<Charge> findByIdAndOwnerId(Long id, Long ownerId);

	/** Painel: pagas no período (recebido no mês, R-008.3). */
	List<Charge> findAllByOwnerIdAndStatusAndPaidAtBetween(Long ownerId, ChargeStatus status, LocalDate from,
			LocalDate to);

	/** Painel: vencidas antes de uma data (em atraso, R-008.4). */
	List<Charge> findAllByOwnerIdAndStatusAndDueDateBeforeOrderByDueDateAscIdAsc(Long ownerId, ChargeStatus status,
			LocalDate date);

	/** Painel: vencimento no período (próximos vencimentos, R-008.5). */
	List<Charge> findAllByOwnerIdAndStatusAndDueDateBetweenOrderByDueDateAscIdAsc(Long ownerId, ChargeStatus status,
			LocalDate from, LocalDate to);

}
