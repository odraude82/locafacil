package br.com.locafacil.owner;

import java.time.Clock;
import java.util.Locale;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.locafacil.owner.OwnerDtos.OwnerResponse;
import br.com.locafacil.owner.OwnerDtos.SignupRequest;
import br.com.locafacil.owner.OwnerDtos.UpdateOwnerRequest;
import br.com.locafacil.shared.BusinessException;

@Service
@EnableConfigurationProperties(OwnerLimits.class)
public class OwnerService {

	private final OwnerRepository owners;

	private final PasswordEncoder passwordEncoder;

	private final Clock clock;

	private final OwnerLimits limits;

	OwnerService(OwnerRepository owners, PasswordEncoder passwordEncoder, Clock clock, OwnerLimits limits) {
		this.owners = owners;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
		this.limits = limits;
	}

	public static String normalizeEmail(String email) {
		return email.strip().toLowerCase(Locale.ROOT);
	}

	@Transactional
	public Owner signup(SignupRequest request) {
		String email = normalizeEmail(request.email());
		if (owners.existsByEmail(email)) {
			throw new BusinessException(HttpStatus.CONFLICT, "EMAIL_ALREADY_USED",
					"Já existe uma conta com este e-mail.");
		}
		var owner = new Owner(request.name().strip(), email, passwordEncoder.encode(request.password()),
				Terms.CURRENT_VERSION, clock.instant());
		return owners.save(owner);
	}

	@Transactional(readOnly = true)
	public OwnerResponse profile(long ownerId) {
		return OwnerResponse.from(load(ownerId), limits);
	}

	@Transactional
	public OwnerResponse update(long ownerId, UpdateOwnerRequest request) {
		var owner = load(ownerId);
		owner.rename(request.name().strip());
		boolean hasType = request.pixKeyType() != null;
		boolean hasKey = request.pixKey() != null && !request.pixKey().isBlank();
		if (hasType != hasKey) {
			throw invalidPixKey("Informe o tipo e a chave Pix juntos.");
		}
		if (hasType) {
			String key = PixKeys.normalize(request.pixKeyType(), request.pixKey())
				.orElseThrow(() -> invalidPixKey("Chave Pix inválida para o tipo escolhido."));
			owner.changePixKey(request.pixKeyType(), key);
		}
		else {
			owner.changePixKey(null, null);
		}
		return OwnerResponse.from(owner, limits);
	}

	@Transactional(readOnly = true)
	public boolean hasPassword(long ownerId, String password) {
		return passwordEncoder.matches(password, load(ownerId).getPasswordHash());
	}

	@Transactional
	public Owner changePassword(long ownerId, String newPassword) {
		var owner = load(ownerId);
		owner.changePasswordHash(passwordEncoder.encode(newPassword));
		return owner;
	}

	private Owner load(long ownerId) {
		return owners.findById(ownerId)
			.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "OWNER_NOT_FOUND", "Conta não encontrada."));
	}

	private static BusinessException invalidPixKey(String message) {
		return new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_PIX_KEY", message);
	}

}
