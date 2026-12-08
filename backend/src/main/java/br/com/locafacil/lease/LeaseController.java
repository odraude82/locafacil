package br.com.locafacil.lease;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.locafacil.auth.OwnerPrincipal;
import br.com.locafacil.lease.LeaseDtos.EndLeaseRequest;
import br.com.locafacil.lease.LeaseDtos.LeaseRequest;
import br.com.locafacil.lease.LeaseDtos.LeaseResponse;
import jakarta.validation.Valid;
import jakarta.validation.groups.Default;

@RestController
@RequestMapping("/api/v1/leases")
class LeaseController {

	private final LeaseService leases;

	LeaseController(LeaseService leases) {
		this.leases = leases;
	}

	@GetMapping
	List<LeaseResponse> list(@AuthenticationPrincipal OwnerPrincipal owner,
			@RequestParam(defaultValue = "ACTIVE") LeaseStatus status) {
		return leases.list(owner.id(), status);
	}

	@GetMapping("/{id}")
	LeaseResponse get(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long id) {
		return leases.get(owner.id(), id);
	}

	@PostMapping
	ResponseEntity<LeaseResponse> create(@AuthenticationPrincipal OwnerPrincipal owner,
			@Validated({ Default.class, LeaseDtos.OnCreate.class }) @RequestBody LeaseRequest body) {
		var created = leases.create(owner.id(), body);
		return ResponseEntity.created(URI.create("/api/v1/leases/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	LeaseResponse update(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long id,
			@Valid @RequestBody LeaseRequest body) {
		return leases.update(owner.id(), id, body);
	}

	@PostMapping("/{id}/end")
	LeaseResponse end(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long id,
			@Valid @RequestBody EndLeaseRequest body) {
		return leases.end(owner.id(), id, body.endedOn());
	}

}
