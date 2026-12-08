package br.com.locafacil.property;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;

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
@Table(name = "properties")
public class Property {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "owner_id", nullable = false, updatable = false)
	private Long ownerId;

	private @Nullable String nickname;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PropertyType type;

	@Column(nullable = false)
	private String street;

	@Column(nullable = false)
	private String number;

	private @Nullable String complement;

	private @Nullable String neighborhood;

	@Column(nullable = false)
	private String city;

	@Column(nullable = false, length = 2)
	private String state;

	@Column(name = "zip_code", length = 8)
	private @Nullable String zipCode;

	@Column(name = "iptu_amount", precision = 12, scale = 2)
	private @Nullable BigDecimal iptuAmount;

	@Column(name = "condo_amount", precision = 12, scale = 2)
	private @Nullable BigDecimal condoAmount;

	@Column(nullable = false)
	private boolean active = true;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected Property() {
	}

	Property(Long ownerId, Instant createdAt) {
		this.ownerId = ownerId;
		this.createdAt = createdAt;
	}

	void update(PropertyDtos.PropertyRequest r) {
		this.nickname = blankToNull(r.nickname());
		this.type = r.type();
		this.street = r.street().strip();
		this.number = r.number().strip();
		this.complement = blankToNull(r.complement());
		this.neighborhood = blankToNull(r.neighborhood());
		this.city = r.city().strip();
		this.state = r.state().strip().toUpperCase(Locale.ROOT);
		this.zipCode = r.zipCode() == null || r.zipCode().isBlank() ? null : r.zipCode().replaceAll("[^0-9]", "");
		this.iptuAmount = r.iptuAmount();
		this.condoAmount = r.condoAmount();
	}

	void setActive(boolean active) {
		this.active = active;
	}

	private static @Nullable String blankToNull(@Nullable String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

	public Long getId() {
		return id;
	}

	public Long getOwnerId() {
		return ownerId;
	}

	public @Nullable String getNickname() {
		return nickname;
	}

	public PropertyType getType() {
		return type;
	}

	public String getStreet() {
		return street;
	}

	public String getNumber() {
		return number;
	}

	public @Nullable String getComplement() {
		return complement;
	}

	public @Nullable String getNeighborhood() {
		return neighborhood;
	}

	public String getCity() {
		return city;
	}

	public String getState() {
		return state;
	}

	public @Nullable String getZipCode() {
		return zipCode;
	}

	public @Nullable BigDecimal getIptuAmount() {
		return iptuAmount;
	}

	public @Nullable BigDecimal getCondoAmount() {
		return condoAmount;
	}

	public boolean isActive() {
		return active;
	}

	/** Nome curto para listas: o apelido, ou rua e número. */
	public String getTitle() {
		return nickname != null ? nickname : street + ", " + number;
	}

}
