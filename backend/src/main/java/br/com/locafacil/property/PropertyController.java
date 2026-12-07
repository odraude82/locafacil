package br.com.locafacil.property;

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
import br.com.locafacil.property.PropertyDtos.PropertyRequest;
import br.com.locafacil.property.PropertyDtos.PropertyResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/properties")
class PropertyController {

	private final PropertyService properties;

	PropertyController(PropertyService properties) {
		this.properties = properties;
	}

	@GetMapping
	List<PropertyResponse> list(@AuthenticationPrincipal OwnerPrincipal owner,
			@RequestParam(defaultValue = "false") boolean archived) {
		return properties.list(owner.id(), archived);
	}

	@GetMapping("/{id}")
	PropertyResponse get(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long id) {
		return properties.get(owner.id(), id);
	}

	@PostMapping
	ResponseEntity<PropertyResponse> create(@AuthenticationPrincipal OwnerPrincipal owner,
			@Valid @RequestBody PropertyRequest body) {
		var created = properties.create(owner.id(), body);
		return ResponseEntity.created(URI.create("/api/v1/properties/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	PropertyResponse update(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long id,
			@Valid @RequestBody PropertyRequest body) {
		return properties.update(owner.id(), id, body);
	}

	@PostMapping("/{id}/archive")
	PropertyResponse archive(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long id) {
		return properties.setActive(owner.id(), id, false);
	}

	@PostMapping("/{id}/unarchive")
	PropertyResponse unarchive(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long id) {
		return properties.setActive(owner.id(), id, true);
	}

}
