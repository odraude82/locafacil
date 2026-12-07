package br.com.locafacil.owner;

import org.jspecify.annotations.Nullable;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class OwnerDtos {

	private OwnerDtos() {
	}

	public record SignupRequest(
			@NotBlank(message = "Informe seu nome.") @Size(max = 120, message = "Use até 120 caracteres.") String name,
			@NotBlank(message = "Informe seu e-mail.") @Email(message = "E-mail inválido.") @Size(max = 254,
					message = "E-mail muito longo.") String email,
			@NotBlank(message = "Informe uma senha.") @Size(min = 8, max = 64,
					message = "A senha deve ter entre 8 e 64 caracteres.") String password) {
	}

	public record UpdateOwnerRequest(
			@NotBlank(message = "Informe seu nome.") @Size(max = 120, message = "Use até 120 caracteres.") String name,
			@Nullable PixKeyType pixKeyType, @Nullable @Size(max = 100, message = "Chave Pix muito longa.") String pixKey) {
	}

	public record OwnerResponse(String name, String email, @Nullable PixKeyType pixKeyType, @Nullable String pixKey) {

		public static OwnerResponse from(Owner owner) {
			return new OwnerResponse(owner.getName(), owner.getEmail(), owner.getPixKeyType(), owner.getPixKey());
		}

	}

}
