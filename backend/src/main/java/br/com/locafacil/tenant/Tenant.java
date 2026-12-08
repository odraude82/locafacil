package br.com.locafacil.tenant;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "tenants")
public class Tenant {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "owner_id", nullable = false, updatable = false)
	private Long ownerId;

	@Column(nullable = false)
	private String name;

	@Column(name = "cpf_encrypted")
	private @Nullable String cpfEncrypted;

	private @Nullable String email;

	private @Nullable String phone;

	@Column(nullable = false)
	private boolean active = true;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected Tenant() {
	}

	Tenant(Long ownerId, Instant createdAt) {
		this.ownerId = ownerId;
		this.createdAt = createdAt;
	}

	void update(String name, @Nullable String email, @Nullable String phone) {
		this.name = name;
		this.email = email;
		this.phone = phone;
	}

	void changeCpfEncrypted(String cpfEncrypted) {
		this.cpfEncrypted = cpfEncrypted;
	}

	void setActive(boolean active) {
		this.active = active;
	}

	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public @Nullable String getCpfEncrypted() {
		return cpfEncrypted;
	}

	public @Nullable String getEmail() {
		return email;
	}

	public @Nullable String getPhone() {
		return phone;
	}

	public boolean isActive() {
		return active;
	}

}
