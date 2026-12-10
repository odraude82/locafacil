package br.com.locafacil.lease;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.locafacil.document.Document;
import br.com.locafacil.document.DocumentKind;
import br.com.locafacil.document.DocumentService;
import br.com.locafacil.lease.LeaseDtos.DocumentSummary;
import br.com.locafacil.lease.LeaseDtos.LeaseRequest;
import br.com.locafacil.lease.LeaseDtos.LeaseResponse;
import br.com.locafacil.property.PropertyRepository;
import br.com.locafacil.shared.BusinessException;
import br.com.locafacil.tenant.TenantRepository;

@Service
public class LeaseService {

	private final LeaseRepository leases;

	private final PropertyRepository properties;

	private final TenantRepository tenants;

	private final Clock clock;

	private final ApplicationEventPublisher events;

	private final DocumentService documents;

	LeaseService(LeaseRepository leases, PropertyRepository properties, TenantRepository tenants, Clock clock,
			ApplicationEventPublisher events, DocumentService documents) {
		this.documents = documents;
		this.leases = leases;
		this.properties = properties;
		this.tenants = tenants;
		this.clock = clock;
		this.events = events;
	}

	@Transactional(readOnly = true)
	public List<LeaseResponse> list(long ownerId, LeaseStatus status) {
		return leases.findAllByOwnerIdAndStatusOrderByStartDateDescIdDesc(ownerId, status)
			.stream()
			.map(LeaseResponse::from)
			.toList();
	}

	@Transactional(readOnly = true)
	public LeaseResponse get(long ownerId, long id) {
		return LeaseResponse.from(load(ownerId, id));
	}

	@Transactional
	public LeaseResponse create(long ownerId, LeaseRequest request) {
		// Imóvel ou inquilino de outro locador: 404, como se não existisse (R-004.1).
		var property = properties.findByIdAndOwnerId(request.propertyId(), ownerId)
			.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "PROPERTY_NOT_FOUND",
					"Imóvel não encontrado."));
		var tenant = tenants.findByIdAndOwnerId(request.tenantId(), ownerId)
			.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "TENANT_NOT_FOUND",
					"Inquilino não encontrado."));
		if (!property.isActive()) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "PROPERTY_ARCHIVED", "Este imóvel está arquivado.");
		}
		if (!tenant.isActive()) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "TENANT_ARCHIVED", "Este inquilino está arquivado.");
		}
		if (leases.existsByPropertyIdAndStatus(property.getId(), LeaseStatus.ACTIVE)) {
			throw new BusinessException(HttpStatus.CONFLICT, "PROPERTY_HAS_ACTIVE_LEASE",
					"Este imóvel já tem um contrato ativo.");
		}
		var lease = new Lease(ownerId, property, tenant, clock.instant());
		lease.update(request);
		var saved = leases.save(lease);
		events.publishEvent(new LeaseEvents.LeaseSaved(saved.getId()));
		return LeaseResponse.from(saved);
	}

	@Transactional
	public LeaseResponse update(long ownerId, long id, LeaseRequest request) {
		var lease = loadActive(ownerId, id);
		lease.update(request);
		events.publishEvent(new LeaseEvents.LeaseSaved(lease.getId()));
		return LeaseResponse.from(lease);
	}

	@Transactional
	public LeaseResponse end(long ownerId, long id, LocalDate endedOn) {
		var lease = loadActive(ownerId, id);
		if (endedOn.isBefore(lease.getStartDate())) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_END_DATE",
					"A data de encerramento não pode ser anterior ao início do contrato.");
		}
		lease.end(endedOn);
		events.publishEvent(new LeaseEvents.LeaseEnded(lease.getId()));
		return LeaseResponse.from(lease);
	}

	/**
	 * Grava o PDF do contrato, ativo ou encerrado, e apaga o anterior na mesma transação (R-004b.5 a
	 * R-004b.7).
	 */
	@Transactional
	public DocumentSummary uploadDocument(long ownerId, long id, @Nullable String filename,
			byte @Nullable [] content) {
		var lease = load(ownerId, id);
		Document document = documents.storePdf(ownerId, DocumentKind.LEASE_CONTRACT, filename, content,
				"contrato.pdf");
		Document previous = lease.replaceDocument(document);
		if (previous != null) {
			documents.delete(previous);
		}
		return DocumentSummary.from(document);
	}

	public record DocumentFile(String filename, String contentType, byte[] content) {
	}

	@Transactional(readOnly = true)
	public DocumentFile document(long ownerId, long id) {
		Document document = documentOf(load(ownerId, id));
		return new DocumentFile(document.getFilename(), document.getContentType(), documents.content(document));
	}

	@Transactional
	public void removeDocument(long ownerId, long id) {
		var lease = load(ownerId, id);
		Document document = documentOf(lease);
		lease.replaceDocument(null);
		documents.delete(document);
	}

	private static Document documentOf(Lease lease) {
		Document document = lease.getDocument();
		if (document == null) {
			throw new BusinessException(HttpStatus.NOT_FOUND, "DOCUMENT_NOT_FOUND", "Este contrato não tem PDF.");
		}
		return document;
	}

	private Lease loadActive(long ownerId, long id) {
		var lease = load(ownerId, id);
		if (lease.getStatus() == LeaseStatus.ENDED) {
			throw new BusinessException(HttpStatus.CONFLICT, "LEASE_ENDED", "Este contrato já foi encerrado.");
		}
		return lease;
	}

	/**
	 * Contrato de outro locador responde como inexistente (404), sem revelar que existe.
	 */
	private Lease load(long ownerId, long id) {
		return leases.findByIdAndOwnerId(id, ownerId)
			.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "LEASE_NOT_FOUND",
					"Contrato não encontrado."));
	}

}
