package br.com.locafacil.pix;

import java.time.format.DateTimeFormatter;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.locafacil.charge.ChargeRepository;
import br.com.locafacil.charge.ChargeStatus;
import br.com.locafacil.lease.LeaseRepository;
import br.com.locafacil.owner.OwnerRepository;
import br.com.locafacil.shared.BusinessException;

@Service
public class PixService {

	private static final DateTimeFormatter COMPETENCE = DateTimeFormatter.ofPattern("MM/yyyy");

	private final ChargeRepository charges;

	private final LeaseRepository leases;

	private final OwnerRepository owners;

	PixService(ChargeRepository charges, LeaseRepository leases, OwnerRepository owners) {
		this.charges = charges;
		this.leases = leases;
		this.owners = owners;
	}

	/** Pix estático da parcela, com a chave do locador e o valor da parcela (spec 006). */
	@Transactional(readOnly = true)
	public PixResponse forCharge(long ownerId, long chargeId) {
		// Parcela de outro locador: 404, como se não existisse (R-006.11).
		var charge = charges.findByIdAndOwnerId(chargeId, ownerId)
			.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "CHARGE_NOT_FOUND",
					"Parcela não encontrada."));
		if (charge.getStatus() != ChargeStatus.PENDING) {
			throw new BusinessException(HttpStatus.CONFLICT, "CHARGE_NOT_PENDING", "Esta parcela não está em aberto.");
		}
		var owner = owners.findById(ownerId).orElseThrow();
		if (owner.getPixKey() == null || owner.getPixKeyType() == null) {
			throw new BusinessException(HttpStatus.CONFLICT, "PIX_KEY_MISSING",
					"Cadastre sua chave Pix em Meus dados para gerar o Pix.");
		}
		var lease = leases.findByIdAndOwnerId(charge.getLeaseId(), ownerId).orElseThrow();
		String payload = new PixPayload(owner.getPixKey(), PixPayload.merchantName(owner.getName()),
				PixPayload.merchantCity(lease.getProperty().getCity()), charge.getAmount(), "LF" + charge.getId(),
				"Aluguel " + charge.getReferenceMonth().format(COMPETENCE))
			.encode();
		return new PixResponse(payload, QrCodeSvg.render(payload), charge.getAmount(), owner.getPixKey(),
				owner.getPixKeyType());
	}

}
