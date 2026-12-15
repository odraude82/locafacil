package br.com.locafacil.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.locafacil.owner.NewPassword;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

/** Troca de senha do locador logado (R-010.6). */
@RestController
class PasswordController {

	record ChangePasswordRequest(@NotBlank(message = "Informe sua senha atual.") String currentPassword,
			@NewPassword String newPassword) {
	}

	private final PasswordService passwords;

	PasswordController(PasswordService passwords) {
		this.passwords = passwords;
	}

	@PutMapping("/api/v1/owners/me/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void change(@AuthenticationPrincipal OwnerPrincipal principal, @Valid @RequestBody ChangePasswordRequest body,
			HttpSession session) {
		passwords.change(principal, body.currentPassword(), body.newPassword(), session);
	}

}
