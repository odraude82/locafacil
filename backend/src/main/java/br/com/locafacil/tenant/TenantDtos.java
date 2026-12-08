package br.com.locafacil.tenant;

import org.jspecify.annotations.Nullable;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class TenantDtos {

	private TenantDtos() {
	}

	/**
	 * @param cpf opcional; na edição, vazio mantém o CPF já gravado.
	 */
	public record TenantRequest(
			@NotBlank(message = "Informe o nome.") @Size(max = 120, message = "Use até 120 caracteres.") String name,
			@Nullable @Size(max = 20, message = "CPF inválido.") String cpf,
			@Nullable @Email(message = "E-mail inválido.") @Size(max = 254, message = "E-mail muito longo.") String email,
			@Nullable @Size(max = 30, message = "Telefone inválido.") String phone) {
	}

	/**
	 * O CPF nunca sai inteiro da API: só a máscara (***.456.789-**).
	 */
	public record TenantResponse(long id, String name, @Nullable String cpfMasked, @Nullable String email,
			@Nullable String phone, boolean active) {
	}

}
