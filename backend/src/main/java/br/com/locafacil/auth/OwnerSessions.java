package br.com.locafacil.auth;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionBindingEvent;
import jakarta.servlet.http.HttpSessionBindingListener;

/**
 * Sessões abertas de cada locador, em memória como as próprias sessões (uma instância só). Permite
 * encerrá-las quando a senha muda (R-010.7).
 */
@Component
class OwnerSessions {

	private static final String ATTRIBUTE = OwnerSessions.class.getName();

	/** A senha mudou: encerra as sessões do locador, menos {@code keep}, depois da transação. */
	record EndSessions(long ownerId, @Nullable HttpSession keep) {
	}

	private final Map<Long, Set<Entry>> sessions = new ConcurrentHashMap<>();

	void register(long ownerId, HttpSession session) {
		// O container avisa a entrada quando ela sai da sessão: logout, expiração ou outro login.
		session.setAttribute(ATTRIBUTE, new Entry(ownerId, session));
	}

	@TransactionalEventListener
	void endSessions(EndSessions event) {
		Object kept = event.keep() == null ? null : event.keep().getAttribute(ATTRIBUTE);
		for (Entry entry : Set.copyOf(sessions.getOrDefault(event.ownerId(), Set.of()))) {
			if (entry != kept) {
				entry.end();
			}
		}
	}

	private final class Entry implements HttpSessionBindingListener {

		private final long ownerId;

		private final HttpSession session;

		Entry(long ownerId, HttpSession session) {
			this.ownerId = ownerId;
			this.session = session;
		}

		void end() {
			try {
				session.invalidate();
			}
			catch (IllegalStateException e) {
				// Já tinha sido encerrada por outra requisição.
			}
		}

		@Override
		public void valueBound(HttpSessionBindingEvent event) {
			sessions.compute(ownerId, (id, found) -> {
				Set<Entry> entries = found == null ? ConcurrentHashMap.newKeySet() : found;
				entries.add(this);
				return entries;
			});
		}

		@Override
		public void valueUnbound(HttpSessionBindingEvent event) {
			sessions.computeIfPresent(ownerId, (id, entries) -> {
				entries.remove(this);
				return entries.isEmpty() ? null : entries;
			});
		}

	}

}
