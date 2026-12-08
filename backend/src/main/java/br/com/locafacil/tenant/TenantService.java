package br.com.locafacil.tenant;

import java.time.Clock;
import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.locafacil.shared.BusinessException;
import br.com.locafacil.shared.Cpf;
import br.com.locafacil.shared.CpfCipher;
import br.com.locafacil.shared.Phones;
import br.com.locafacil.tenant.TenantDtos.TenantRequest;
import br.com.locafacil.tenant.TenantDtos.TenantResponse;

@Service
public class TenantService {

	private final TenantRepository tenants;

	private final CpfCipher cpfCipher;

	private final Clock clock;

	TenantService(TenantRepository tenants, CpfCipher cpfCipher, Clock clock) {
		this.tenants = tenants;
		this.cpfCipher = cpfCipher;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<TenantResponse> list(long ownerId, boolean archived) {
		return tenants.findAllByOwnerIdAndActiveOrderByNameAsc(ownerId, !archived)
			.stream()
			.map(this::toResponse)
			.toList();
	}

	@Transactional(readOnly = true)
	public TenantResponse get(long ownerId, long id) {
		return toResponse(load(ownerId, id));
	}

	@Transactional
	public TenantResponse create(long ownerId, TenantRequest request) {
		var tenant = new Tenant(ownerId, clock.instant());
		apply(tenant, request);
		return toResponse(tenants.save(tenant));
	}

	@Transactional
	public TenantResponse update(long ownerId, long id, TenantRequest request) {
		var tenant = load(ownerId, id);
		apply(tenant, request);
		return toResponse(tenant);
	}

	@Transactional
	public TenantResponse setActive(long ownerId, long id, boolean active) {
		var tenant = load(ownerId, id);
		if (!active && tenants.hasActiveLease(id)) {
			throw new BusinessException(HttpStatus.CONFLICT, "HAS_ACTIVE_LEASE",
					"Encerre o contrato ativo antes de arquivar.");
		}
		tenant.setActive(active);
		return toResponse(tenant);
	}

	private void apply(Tenant tenant, TenantRequest request) {
		String email = blankToNull(request.email());
		String phone = blankToNull(request.phone());
		if (phone != null) {
			phone = Phones.normalize(phone)
				.orElseThrow(() -> invalid("INVALID_PHONE", "Telefone inválido. Use DDD + número."));
		}
		tenant.update(request.name().strip(), email == null ? null : email.toLowerCase(Locale.ROOT), phone);
		String cpf = blankToNull(request.cpf());
		if (cpf != null) {
			String digits = Cpf.normalize(cpf).orElseThrow(() -> invalid("INVALID_CPF", "CPF inválido."));
			tenant.changeCpfEncrypted(cpfCipher.encrypt(digits));
		}
	}

	private TenantResponse toResponse(Tenant t) {
		String masked = t.getCpfEncrypted() == null ? null : Cpf.mask(cpfCipher.decrypt(t.getCpfEncrypted()));
		return new TenantResponse(t.getId(), t.getName(), masked, t.getEmail(), t.getPhone(), t.isActive());
	}

	/**
	 * Inquilino de outro locador responde como inexistente (404), sem revelar que existe.
	 */
	private Tenant load(long ownerId, long id) {
		return tenants.findByIdAndOwnerId(id, ownerId)
			.orElseThrow(
					() -> new BusinessException(HttpStatus.NOT_FOUND, "TENANT_NOT_FOUND", "Inquilino não encontrado."));
	}

	private static BusinessException invalid(String code, String message) {
		return new BusinessException(HttpStatus.BAD_REQUEST, code, message);
	}

	private static @Nullable String blankToNull(@Nullable String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
