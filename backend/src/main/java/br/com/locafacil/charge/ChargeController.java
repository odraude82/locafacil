package br.com.locafacil.charge;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import br.com.locafacil.auth.OwnerPrincipal;

@RestController
class ChargeController {

	private final ChargeService charges;

	ChargeController(ChargeService charges) {
		this.charges = charges;
	}

	@GetMapping("/api/v1/leases/{leaseId}/charges")
	List<ChargeResponse> listForLease(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long leaseId) {
		return charges.listForLease(owner.id(), leaseId);
	}

}
