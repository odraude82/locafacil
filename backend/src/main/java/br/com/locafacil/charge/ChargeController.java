package br.com.locafacil.charge;

import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.locafacil.auth.OwnerPrincipal;
import jakarta.validation.Valid;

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

	@GetMapping("/api/v1/charges/{chargeId}/amount-due")
	AmountDue amountDue(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long chargeId,
			@RequestParam(required = false) @Nullable LocalDate date) {
		return charges.amountDue(owner.id(), chargeId, date);
	}

	@PostMapping("/api/v1/charges/{chargeId}/payment")
	ChargeResponse pay(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long chargeId,
			@Valid @RequestBody PaymentRequest payment) {
		return charges.pay(owner.id(), chargeId, payment);
	}

	@DeleteMapping("/api/v1/charges/{chargeId}/payment")
	ChargeResponse undoPayment(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long chargeId) {
		return charges.undoPayment(owner.id(), chargeId);
	}

}
