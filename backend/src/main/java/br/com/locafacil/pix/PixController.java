package br.com.locafacil.pix;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import br.com.locafacil.auth.OwnerPrincipal;

@RestController
class PixController {

	private final PixService pix;

	PixController(PixService pix) {
		this.pix = pix;
	}

	@GetMapping("/api/v1/charges/{chargeId}/pix")
	PixResponse forCharge(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long chargeId) {
		return pix.forCharge(owner.id(), chargeId);
	}

}
