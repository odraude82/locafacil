package br.com.locafacil.auth;

import java.sql.Timestamp;
import java.time.Instant;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Tabela password_reset_tokens. Em SQL, porque trocar o link precisa ser uma operação atômica. */
@Repository
class PasswordResetTokens {

	private final JdbcClient jdbc;

	PasswordResetTokens(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Grava o link do locador no lugar do anterior, se houver. */
	void replace(long ownerId, String tokenHash, Instant expiresAt) {
		jdbc.sql("""
				insert into password_reset_tokens (owner_id, token_hash, expires_at)
				values (:ownerId, :tokenHash, :expiresAt)
				on conflict (owner_id) do update
				set token_hash = excluded.token_hash, expires_at = excluded.expires_at
				""")
			.param("ownerId", ownerId)
			.param("tokenHash", tokenHash)
			.param("expiresAt", Timestamp.from(expiresAt))
			.update();
	}

}
