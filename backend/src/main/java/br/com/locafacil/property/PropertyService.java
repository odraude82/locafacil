package br.com.locafacil.property;

import java.time.Clock;
import java.util.List;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.locafacil.owner.OwnerLimits;
import br.com.locafacil.owner.OwnerRepository;
import br.com.locafacil.property.PropertyDtos.PropertyRequest;
import br.com.locafacil.property.PropertyDtos.PropertyResponse;
import br.com.locafacil.shared.BusinessException;

@Service
@EnableConfigurationProperties(OwnerLimits.class)
public class PropertyService {

	private final PropertyRepository properties;

	private final OwnerRepository owners;

	private final OwnerLimits limits;

	private final Clock clock;

	private final ApplicationEventPublisher events;

	PropertyService(PropertyRepository properties, OwnerRepository owners, OwnerLimits limits, Clock clock,
			ApplicationEventPublisher events) {
		this.properties = properties;
		this.owners = owners;
		this.limits = limits;
		this.clock = clock;
		this.events = events;
	}

	@Transactional(readOnly = true)
	public List<PropertyResponse> list(long ownerId, boolean archived) {
		return properties.findAllByOwnerIdAndActiveOrderByIdAsc(ownerId, !archived)
			.stream()
			.map(PropertyResponse::from)
			.toList();
	}

	@Transactional(readOnly = true)
	public PropertyResponse get(long ownerId, long id) {
		return PropertyResponse.from(load(ownerId, id));
	}

	@Transactional
	public PropertyResponse create(long ownerId, PropertyRequest request) {
		owners.lockById(ownerId);
		requireFreeSlot(ownerId);
		var property = new Property(ownerId, clock.instant());
		property.update(request);
		return PropertyResponse.from(properties.save(property));
	}

	@Transactional
	public PropertyResponse update(long ownerId, long id, PropertyRequest request) {
		var property = load(ownerId, id);
		property.update(request);
		events.publishEvent(new PropertyUpdated(property.getId()));
		return PropertyResponse.from(property);
	}

	@Transactional
	public PropertyResponse setActive(long ownerId, long id, boolean active) {
		// Antes de ler o imóvel, para decidir com a situação atual dele.
		owners.lockById(ownerId);
		var property = load(ownerId, id);
		if (active && !property.isActive()) {
			requireFreeSlot(ownerId);
		}
		if (!active && properties.hasActiveLease(id)) {
			throw new BusinessException(HttpStatus.CONFLICT, "HAS_ACTIVE_LEASE",
					"Encerre o contrato ativo antes de arquivar.");
		}
		property.setActive(active);
		return PropertyResponse.from(property);
	}

	/** Chamar com a linha do locador bloqueada; senão, dois pedidos simultâneos furam o limite. */
	private void requireFreeSlot(long ownerId) {
		int limit = limits.activeProperties();
		if (properties.countByOwnerIdAndActiveTrue(ownerId) >= limit) {
			throw new BusinessException(HttpStatus.CONFLICT, "PROPERTY_LIMIT_REACHED", limit == 1
					? "Por enquanto, cada conta pode ter 1 imóvel ativo. Para usar outro, arquive o atual."
					: "Por enquanto, cada conta pode ter %d imóveis ativos. Para usar outro, arquive um deles."
						.formatted(limit));
		}
	}

	/**
	 * Imóvel de outro locador responde como inexistente (404), sem revelar que existe.
	 */
	private Property load(long ownerId, long id) {
		return properties.findByIdAndOwnerId(id, ownerId)
			.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "PROPERTY_NOT_FOUND",
					"Imóvel não encontrado."));
	}

}
