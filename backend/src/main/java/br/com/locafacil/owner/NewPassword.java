package br.com.locafacil.owner;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

import org.jspecify.annotations.Nullable;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Regra única para senha nova: cadastro, redefinição e troca (R-010.5, R-010.6). */
@NotBlank(message = "Informe uma senha.")
@Size(min = 8, max = 64, message = "A senha deve ter entre 8 e 64 caracteres.")
@Constraint(validatedBy = NewPassword.FitsBcrypt.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER })
@Retention(RetentionPolicy.RUNTIME)
public @interface NewPassword {

	String message() default "Senha longa demais. Use menos letras acentuadas ou símbolos.";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

	/** O BCrypt recusa mais de 72 bytes, e letra acentuada ou emoji ocupa mais de um. */
	final class FitsBcrypt implements ConstraintValidator<NewPassword, String> {

		@Override
		public boolean isValid(@Nullable String password, ConstraintValidatorContext context) {
			// Acima de 64 caracteres, o @Size já avisa.
			return password == null || password.length() > 64
					|| password.getBytes(StandardCharsets.UTF_8).length <= 72;
		}

	}

}
