package br.com.locafacil.charge;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import br.com.locafacil.lease.LeaseRepository;
import br.com.locafacil.lease.LeaseStatus;

/**
 * Job diário (R-005.7): mantém a janela de 12 meses de parcelas de todos os contratos ativos. Cada
 * contrato roda na própria transação, para um erro não interromper os demais.
 */
@Component
public class ChargeGenerationJob {

	private static final Logger log = LoggerFactory.getLogger(ChargeGenerationJob.class);

	private final LeaseRepository leases;

	private final ChargeService charges;

	ChargeGenerationJob(LeaseRepository leases, ChargeService charges) {
		this.leases = leases;
		this.charges = charges;
	}

	@Scheduled(cron = "0 0 6 * * *", zone = "America/Sao_Paulo")
	public void generateDaily() {
		int failures = 0;
		var ids = leases.findIdsByStatus(LeaseStatus.ACTIVE);
		for (Long leaseId : ids) {
			try {
				charges.sync(leaseId);
			}
			catch (RuntimeException e) {
				failures++;
				// Só o id: nada de dados pessoais no log.
				log.error("Falha ao gerar parcelas do contrato {}", leaseId, e);
			}
		}
		log.info("Parcelas: {} contratos ativos verificados, {} com falha", ids.size(), failures);
	}

}
