import { inject } from '@angular/core';
import { CanMatchFn, Router } from '@angular/router';

import { AuthStore } from './auth-store';

// inject() só funciona antes do primeiro await: depois dele não há mais contexto de injeção.

/** Só deixa entrar quem tem sessão; os demais vão para a tela de login. */
export const authGuard: CanMatchFn = async () => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  await auth.ensureLoaded();
  return auth.isLoggedIn() || router.createUrlTree(['/entrar']);
};

/**
 * Página inicial (spec 009): só para visitantes. Com sessão, a rota é ignorada (sem redirecionar) e
 * o mesmo "/" cai no painel.
 */
export const visitorGuard: CanMatchFn = async () => {
  const auth = inject(AuthStore);
  await auth.ensureLoaded();
  return !auth.isLoggedIn();
};

/** Telas de login e cadastro: quem já está logado vai para o início. */
export const guestGuard: CanMatchFn = async () => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  await auth.ensureLoaded();
  return !auth.isLoggedIn() || router.createUrlTree(['/']);
};
