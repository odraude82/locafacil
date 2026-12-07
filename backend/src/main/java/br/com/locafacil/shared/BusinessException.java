package br.com.locafacil.shared;

import org.springframework.http.HttpStatus;

/**
 * Erro de regra de negócio com mensagem segura para exibir ao usuário (pt-BR).
 */
public class BusinessException extends RuntimeException {

	private final HttpStatus status;

	private final String code;

	public BusinessException(HttpStatus status, String code, String message) {
		super(message);
		this.status = status;
		this.code = code;
	}

	public HttpStatus status() {
		return status;
	}

	public String code() {
		return code;
	}

}
