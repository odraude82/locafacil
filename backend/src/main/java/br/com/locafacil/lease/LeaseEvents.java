package br.com.locafacil.lease;

/**
 * Eventos publicados na mesma transação da alteração do contrato. As parcelas (spec 005) escutam
 * estes eventos, para o pacote lease não depender do pacote charge.
 */
public final class LeaseEvents {

	private LeaseEvents() {
	}

	/** Contrato criado ou com os termos alterados. */
	public record LeaseSaved(long leaseId) {
	}

	public record LeaseEnded(long leaseId) {
	}

}
