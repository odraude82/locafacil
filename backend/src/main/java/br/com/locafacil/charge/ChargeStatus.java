package br.com.locafacil.charge;

/** Atraso não é status: é PENDING com vencimento antes de hoje, calculado na consulta. */
public enum ChargeStatus {

	PENDING, PAID, CANCELED

}
