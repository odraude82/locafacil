package br.com.locafacil.auth;

import java.util.Collection;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Locador autenticado. Fica na sessão; o hash da senha é apagado após o login.
 */
public final class OwnerPrincipal implements UserDetails, CredentialsContainer {

	private static final List<GrantedAuthority> AUTHORITIES = List.of(new SimpleGrantedAuthority("ROLE_OWNER"));

	private final long id;

	private final String email;

	private @Nullable String passwordHash;

	OwnerPrincipal(long id, String email, @Nullable String passwordHash) {
		this.id = id;
		this.email = email;
		this.passwordHash = passwordHash;
	}

	public long id() {
		return id;
	}

	@Override
	public String getUsername() {
		return email;
	}

	@Override
	public @Nullable String getPassword() {
		return passwordHash;
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return AUTHORITIES;
	}

	@Override
	public void eraseCredentials() {
		passwordHash = null;
	}

}
