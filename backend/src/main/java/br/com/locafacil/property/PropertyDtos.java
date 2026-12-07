package br.com.locafacil.property;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public final class PropertyDtos {

	private PropertyDtos() {
	}

	private static final String UFS = "AC|AL|AP|AM|BA|CE|DF|ES|GO|MA|MT|MS|MG|PA|PB|PR|PE|PI|RJ|RN|RS|RO|RR|SC|SP|SE|TO";

	public record PropertyRequest(@Nullable @Size(max = 80, message = "Use até 80 caracteres.") String nickname,
			@NotNull(message = "Escolha o tipo do imóvel.") PropertyType type,
			@NotBlank(message = "Informe a rua.") @Size(max = 150, message = "Use até 150 caracteres.") String street,
			@NotBlank(message = "Informe o número.") @Size(max = 20, message = "Use até 20 caracteres.") String number,
			@Nullable @Size(max = 80, message = "Use até 80 caracteres.") String complement,
			@Nullable @Size(max = 80, message = "Use até 80 caracteres.") String neighborhood,
			@NotBlank(message = "Informe a cidade.") @Size(max = 80, message = "Use até 80 caracteres.") String city,
			@NotBlank(message = "Informe a UF.") @Pattern(regexp = "(?i)" + UFS, message = "UF inválida.") String state,
			@Nullable @Pattern(regexp = "^$|^[0-9]{5}-?[0-9]{3}$", message = "CEP inválido.") String zipCode,
			@Nullable @PositiveOrZero(message = "Informe um valor positivo.") @Digits(integer = 10, fraction = 2,
					message = "Use no máximo 2 casas decimais.") BigDecimal iptuAmount,
			@Nullable @PositiveOrZero(message = "Informe um valor positivo.") @Digits(integer = 10, fraction = 2,
					message = "Use no máximo 2 casas decimais.") BigDecimal condoAmount) {
	}

	public record PropertyResponse(long id, @Nullable String nickname, PropertyType type, String street,
			String number, @Nullable String complement, @Nullable String neighborhood, String city, String state,
			@Nullable String zipCode, @Nullable BigDecimal iptuAmount, @Nullable BigDecimal condoAmount,
			boolean active) {

		static PropertyResponse from(Property p) {
			return new PropertyResponse(p.getId(), p.getNickname(), p.getType(), p.getStreet(), p.getNumber(),
					p.getComplement(), p.getNeighborhood(), p.getCity(), p.getState(), p.getZipCode(),
					p.getIptuAmount(), p.getCondoAmount(), p.isActive());
		}

	}

}
