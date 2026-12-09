package br.com.locafacil.lease;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

	LeaseService(LeaseRepository leases, PropertyRepository properties, TenantRepository tenants, Clock clock,
			ApplicationEventPublisher events) {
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
