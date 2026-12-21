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

/** Telas de login e cadastro: quem já está logado vai para o início. */
export const guestGuard: CanMatchFn = async () => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  await auth.ensureLoaded();
  return !auth.isLoggedIn() || router.createUrlTree(['/']);
};
