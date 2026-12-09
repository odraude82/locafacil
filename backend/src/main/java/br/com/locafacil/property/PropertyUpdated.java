package br.com.locafacil.property;

/** Publicado na mesma transação quando o imóvel é editado (condomínio e IPTU podem ter mudado). */
public record PropertyUpdated(long propertyId) {
}
