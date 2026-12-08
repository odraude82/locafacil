package br.com.locafacil.tenant;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.locafacil.auth.OwnerPrincipal;
import br.com.locafacil.tenant.TenantDtos.TenantRequest;
import br.com.locafacil.tenant.TenantDtos.TenantResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tenants")
class TenantController {

	private final TenantService tenants;

	TenantController(TenantService tenants) {
		this.tenants = tenants;
	}

	@GetMapping
	List<TenantResponse> list(@AuthenticationPrincipal OwnerPrincipal owner,
			@RequestParam(defaultValue = "false") boolean archived) {
		return tenants.list(owner.id(), archived);
	}

	@GetMapping("/{id}")
	TenantResponse get(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long id) {
		return tenants.get(owner.id(), id);
	}

	@PostMapping
	ResponseEntity<TenantResponse> create(@AuthenticationPrincipal OwnerPrincipal owner,
			@Valid @RequestBody TenantRequest body) {
		var created = tenants.create(owner.id(), body);
		return ResponseEntity.created(URI.create("/api/v1/tenants/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	TenantResponse update(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long id,
			@Valid @RequestBody TenantRequest body) {
		return tenants.update(owner.id(), id, body);
	}

	@PostMapping("/{id}/archive")
	TenantResponse archive(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long id) {
		return tenants.setActive(owner.id(), id, false);
	}

	@PostMapping("/{id}/unarchive")
	TenantResponse unarchive(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long id) {
		return tenants.setActive(owner.id(), id, true);
	}

}
