package br.com.locafacil.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.locafacil.auth.OwnerSessions.EndSessions;
import br.com.locafacil.owner.OwnerRepository;
import br.com.locafacil.owner.OwnerService;
import br.com.locafacil.shared.BusinessException;
import jakarta.servlet.http.HttpSession;

/** "Esqueci minha senha" e troca de senha (spec 010). */
@Service
class PasswordService {

	static final Duration TOKEN_VALIDITY = Duration.ofHours(1);

	static final int MAX_REQUESTS_PER_HOUR = 3;

	private final OwnerRepository ownerRepository;

	private final OwnerService owners;

	private final PasswordResetTokens tokens;

	private final PasswordEmails emails;

	private final LoginAttemptLimiter loginAttempts;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	private final SlidingWindowLimiter requests;

	PasswordService(OwnerRepository ownerRepository, OwnerService owners, PasswordResetTokens tokens,
			PasswordEmails emails, LoginAttemptLimiter loginAttempts, ApplicationEventPublisher events, Clock clock) {
		this.ownerRepository = ownerRepository;
		this.owners = owners;
		this.tokens = tokens;
		this.emails = emails;
		this.loginAttempts = loginAttempts;
		this.events = events;
		this.clock = clock;
		this.requests = new SlidingWindowLimiter(MAX_REQUESTS_PER_HOUR, Duration.ofHours(1), clock);
	}

	/**
	 * Envia o link, se a conta existir e o limite por e-mail permitir. Tudo em segundo plano: a resposta
	 * sai no mesmo tempo com ou sem conta (R-010.1).
	 */
	@Async
	@Transactional
	void requestLink(String rawEmail) {
		String email = OwnerService.normalizeEmail(rawEmail);
		if (!requests.tryAcquire(email)) {
			return;
		}
		ownerRepository.findByEmail(email).ifPresent(owner -> {
			String token = ResetToken.generate();
			tokens.replace(owner.getId(), ResetToken.hash(token), clock.instant().plus(TOKEN_VALIDITY));
			events.publishEvent(emails.resetLink(owner, token));
		});
	}

	/** Troca a senha pelo link. Se algo falhar, a transação desfaz tudo e o link continua valendo. */
	@Transactional
	void reset(@Nullable String token, String newPassword) {
		long ownerId = Optional.ofNullable(token)
			.flatMap(value -> tokens.consume(ResetToken.hash(value), clock.instant()))
			.orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_RESET_TOKEN",
					"Este link não é válido ou já venceu. Peça um novo."));
		changeTo(ownerId, newPassword, null);
	}

	/** Troca a senha do locador logado; a sessão atual continua, as outras são encerradas. */
	@Transactional
	void change(OwnerPrincipal principal, String currentPassword, String newPassword, HttpSession session) {
		// Mesmo limite do login: com a sessão aberta, também não dá para adivinhar a senha.
		if (loginAttempts.isBlocked(principal.getUsername())) {
			throw LoginAttemptLimiter.tooManyAttempts();
		}
		if (!owners.hasPassword(principal.id(), currentPassword)) {
			loginAttempts.recordFailure(principal.getUsername());
			throw new BusinessException(HttpStatus.BAD_REQUEST, "WRONG_PASSWORD", "A senha atual está incorreta.");
		}
		tokens.delete(principal.id());
		changeTo(principal.id(), newPassword, session);
	}

	private void changeTo(long ownerId, String newPassword, @Nullable HttpSession keep) {
		var owner = owners.changePassword(ownerId, newPassword);
		loginAttempts.reset(owner.getEmail());
		events.publishEvent(new EndSessions(ownerId, keep));
		events.publishEvent(emails.passwordChanged(owner, ZonedDateTime.now(clock)));
	}

}
