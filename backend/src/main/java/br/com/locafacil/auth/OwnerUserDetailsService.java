package br.com.locafacil.auth;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.locafacil.owner.OwnerRepository;
import br.com.locafacil.owner.OwnerService;

@Service
class OwnerUserDetailsService implements UserDetailsService {

	private final OwnerRepository owners;

	OwnerUserDetailsService(OwnerRepository owners) {
		this.owners = owners;
	}

	@Override
	@Transactional(readOnly = true)
	public UserDetails loadUserByUsername(String email) {
		return owners.findByEmail(OwnerService.normalizeEmail(email))
			.map(o -> new OwnerPrincipal(o.getId(), o.getEmail(), o.getPasswordHash()))
			.orElseThrow(() -> new UsernameNotFoundException("not found"));
	}

}
