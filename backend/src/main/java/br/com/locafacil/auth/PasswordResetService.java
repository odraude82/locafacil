package br.com.locafacil.auth;

import java.time.Clock;
import java.time.Duration;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.locafacil.owner.OwnerRepository;
import br.com.locafacil.owner.OwnerService;

/** "Esqueci minha senha" (spec 010). */
@Service
class PasswordResetService {

	static final Duration TOKEN_VALIDITY = Duration.ofHours(1);

	static final int MAX_REQUESTS_PER_HOUR = 3;

	private final OwnerRepository owners;

	private final PasswordResetTokens tokens;

	private final PasswordEmails emails;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	private final SlidingWindowLimiter requests;

	PasswordResetService(OwnerRepository owners, PasswordResetTokens tokens, PasswordEmails emails,
			ApplicationEventPublisher events, Clock clock) {
		this.owners = owners;
		this.tokens = tokens;
		this.emails = emails;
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
		owners.findByEmail(email).ifPresent(owner -> {
			String token = ResetToken.generate();
			tokens.replace(owner.getId(), ResetToken.hash(token), clock.instant().plus(TOKEN_VALIDITY));
			events.publishEvent(emails.resetLink(owner, token));
		});
	}

}
