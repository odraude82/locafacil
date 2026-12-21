package br.com.locafacil.auth;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.locafacil.auth.IpLimits.Action;
import br.com.locafacil.owner.NewPassword;
import br.com.locafacil.owner.OwnerDtos.OwnerResponse;
import br.com.locafacil.owner.OwnerDtos.SignupRequest;
import br.com.locafacil.owner.OwnerService;
import br.com.locafacil.shared.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

	record LoginRequest(@NotBlank(message = "Informe seu e-mail.") String email,
			@NotBlank(message = "Informe sua senha.") String password) {
	}

	record ForgotPasswordRequest(
			@NotBlank(message = "Informe seu e-mail.") @Email(message = "E-mail inválido.") @Size(max = 254,
					message = "E-mail muito longo.") String email) {
	}

	record ResetPasswordRequest(@Nullable String token, @NewPassword String newPassword) {
	}

	private final OwnerService owners;

	private final AuthenticationManager authenticationManager;

	private final SecurityContextRepository securityContextRepository;

	private final LoginAttemptLimiter limiter;

	private final PasswordService passwords;

	private final OwnerSessions sessions;

	private final IpLimits ipLimits;

	private final SignupInvite invite;

	AuthController(OwnerService owners, AuthenticationManager authenticationManager,
			SecurityContextRepository securityContextRepository, LoginAttemptLimiter limiter,
			PasswordService passwords, OwnerSessions sessions, IpLimits ipLimits, SignupInvite invite) {
		this.owners = owners;
		this.authenticationManager = authenticationManager;
		this.securityContextRepository = securityContextRepository;
		this.limiter = limiter;
		this.passwords = passwords;
		this.sessions = sessions;
		this.ipLimits = ipLimits;
		this.invite = invite;
	}

	@PostMapping("/signup")
	@ResponseStatus(HttpStatus.CREATED)
	OwnerResponse signup(@Valid @RequestBody SignupRequest body, HttpServletRequest request,
			HttpServletResponse response) {
		ipLimits.check(Action.INVALID_INVITE, request);
		ipLimits.check(Action.SIGNUP, request);
		// Antes do e-mail: sem convite, não dá para descobrir quem tem conta (R-013.4).
		if (!invite.accepts(body.inviteCode())) {
			ipLimits.record(Action.INVALID_INVITE, request);
			throw new BusinessException(HttpStatus.FORBIDDEN, "INVALID_INVITE",
					"Convite inválido. Peça um novo a quem convidou você.");
		}
		var owner = owners.signup(body);
		ipLimits.record(Action.SIGNUP, request);
		var principal = new OwnerPrincipal(owner.getId(), owner.getEmail(), null);
		startSession(UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()),
				request, response);
		return owners.profile(owner.getId());
	}

	@PostMapping("/login")
	OwnerResponse login(@Valid @RequestBody LoginRequest body, HttpServletRequest request,
			HttpServletResponse response) {
		ipLimits.check(Action.LOGIN_FAILURE, request);
		String email = OwnerService.normalizeEmail(body.email());
		if (limiter.isBlocked(email)) {
			throw LoginAttemptLimiter.tooManyAttempts();
		}
		Authentication authentication;
		try {
			authentication = authenticationManager
				.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(email, body.password()));
		}
		catch (AuthenticationException ex) {
			limiter.recordFailure(email);
			ipLimits.record(Action.LOGIN_FAILURE, request);
			throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "E-mail ou senha inválidos.");
		}
		limiter.reset(email);
		startSession(authentication, request, response);
		return owners.profile(((OwnerPrincipal) authentication.getPrincipal()).id());
	}

	/** Mesma resposta com ou sem conta, para não revelar quem é cliente (R-010.1). */
	@PostMapping("/forgot-password")
	@ResponseStatus(HttpStatus.ACCEPTED)
	void forgotPassword(@Valid @RequestBody ForgotPasswordRequest body, HttpServletRequest request) {
		ipLimits.check(Action.RESET_REQUEST, request);
		ipLimits.record(Action.RESET_REQUEST, request);
		passwords.requestLink(body.email());
	}

	/** Não faz login: o locador entra com a senha nova (R-010.5). */
	@PostMapping("/reset-password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void resetPassword(@Valid @RequestBody ResetPasswordRequest body, HttpServletRequest request) {
		ipLimits.check(Action.INVALID_RESET_TOKEN, request);
		try {
			passwords.reset(body.token(), body.newPassword());
		}
		catch (BusinessException e) {
			ipLimits.record(Action.INVALID_RESET_TOKEN, request);
			throw e;
		}
	}

	@GetMapping("/me")
	OwnerResponse me(@AuthenticationPrincipal OwnerPrincipal principal) {
		return owners.profile(principal.id());
	}

	private void startSession(Authentication authentication, HttpServletRequest request,
			HttpServletResponse response) {
		// Troca o ID da sessão para evitar fixação de sessão.
		if (request.getSession(false) != null) {
			request.changeSessionId();
		}
		var context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
		securityContextRepository.saveContext(context, request, response);
		sessions.register(((OwnerPrincipal) authentication.getPrincipal()).id(), request.getSession());
	}

}
