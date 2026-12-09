package br.com.locafacil.charge;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Parcelas são lidas pelo contrato, cuja posse é verificada antes (findByIdAndOwnerId do contrato).
 */
public interface ChargeRepository extends JpaRepository<Charge, Long> {

	List<Charge> findAllByLeaseIdOrderByDueDateAscIdAsc(Long leaseId);

}
