package br.com.locafacil.owner;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.locafacil.auth.OwnerPrincipal;
import br.com.locafacil.owner.OwnerDtos.OwnerResponse;
import br.com.locafacil.owner.OwnerDtos.UpdateOwnerRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/owners")
class OwnerController {

	private final OwnerService owners;

	OwnerController(OwnerService owners) {
		this.owners = owners;
	}

	@PutMapping("/me")
	OwnerResponse updateMe(@AuthenticationPrincipal OwnerPrincipal principal,
			@Valid @RequestBody UpdateOwnerRequest body) {
		return owners.update(principal.id(), body);
	}

}
