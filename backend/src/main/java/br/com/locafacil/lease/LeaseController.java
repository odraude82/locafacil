package br.com.locafacil.lease;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import br.com.locafacil.auth.OwnerPrincipal;
import br.com.locafacil.lease.LeaseDtos.DocumentSummary;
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

	/** PDF do contrato (spec 004b): envia ou substitui. Sem o campo, DOCUMENT_REQUIRED. */
	@PutMapping(path = "/{id}/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	DocumentSummary uploadDocument(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long id,
			@RequestPart(name = "file", required = false) @Nullable MultipartFile file) throws IOException {
		return leases.uploadDocument(owner.id(), id, file == null ? null : file.getOriginalFilename(),
				file == null ? null : file.getBytes());
	}

	/** Abre no navegador, com o nome original para quem quiser baixar (R-004b.8). */
	@GetMapping("/{id}/document")
	ResponseEntity<byte[]> document(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long id) {
		var file = leases.document(owner.id(), id);
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(file.contentType()))
			.header(HttpHeaders.CONTENT_DISPOSITION,
					ContentDisposition.inline().filename(file.filename(), StandardCharsets.UTF_8).build().toString())
			.header("X-Content-Type-Options", "nosniff")
			.body(file.content());
	}

	@DeleteMapping("/{id}/document")
	ResponseEntity<Void> removeDocument(@AuthenticationPrincipal OwnerPrincipal owner, @PathVariable long id) {
		leases.removeDocument(owner.id(), id);
		return ResponseEntity.noContent().build();
	}

}
