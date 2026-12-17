package br.com.locafacil.owner;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "owners")
public class Owner {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private String name;

	@Column(nullable = false, unique = true)
	private String email;

	@Column(name = "password_hash", nullable = false)
	private String passwordHash;

	@Enumerated(EnumType.STRING)
	@Column(name = "pix_key_type")
	private @Nullable PixKeyType pixKeyType;

	@Column(name = "pix_key")
	private @Nullable String pixKey;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	/** Versão dos termos aceita no cadastro (spec 012). Nula nas contas anteriores. */
	@Column(name = "terms_version", updatable = false)
	private @Nullable String termsVersion;

	@Column(name = "terms_accepted_at", updatable = false)
	private @Nullable Instant termsAcceptedAt;

	protected Owner() {
	}

	/** Criar a conta é o aceite dos termos (R-012.6). */
	Owner(String name, String email, String passwordHash, String termsVersion, Instant createdAt) {
		this.name = name;
		this.email = email;
		this.passwordHash = passwordHash;
		this.termsVersion = termsVersion;
		this.termsAcceptedAt = createdAt;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getEmail() {
		return email;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public @Nullable PixKeyType getPixKeyType() {
		return pixKeyType;
	}

	public @Nullable String getPixKey() {
		return pixKey;
	}

	void rename(String name) {
		this.name = name;
	}

	void changePasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	void changePixKey(@Nullable PixKeyType type, @Nullable String key) {
		this.pixKeyType = type;
		this.pixKey = key;
	}

}
