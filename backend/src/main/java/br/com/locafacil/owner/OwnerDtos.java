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
			@NewPassword String password,
			@Nullable @Size(max = 100, message = "Código muito longo.") String inviteCode) {
	}

	public record UpdateOwnerRequest(
			@NotBlank(message = "Informe seu nome.") @Size(max = 120, message = "Use até 120 caracteres.") String name,
			@Nullable PixKeyType pixKeyType, @Nullable @Size(max = 100, message = "Chave Pix muito longa.") String pixKey) {
	}

	/** propertyLimit: imóveis ativos que a conta pode ter (spec 011), para a tela não repetir o número. */
	public record OwnerResponse(String name, String email, @Nullable PixKeyType pixKeyType, @Nullable String pixKey,
			int propertyLimit) {

		public static OwnerResponse from(Owner owner, OwnerLimits limits) {
			return new OwnerResponse(owner.getName(), owner.getEmail(), owner.getPixKeyType(), owner.getPixKey(),
					limits.activeProperties());
		}

	}

}
