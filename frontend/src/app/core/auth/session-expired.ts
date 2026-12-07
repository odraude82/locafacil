import { HttpErrorResponse, HttpHandlerFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';

import { AuthStore } from './auth-store';

/** Se a sessão expirar no meio do uso, volta para a tela de login. */
export function sessionExpiredInterceptor(req: HttpRequest<unknown>, next: HttpHandlerFn) {
  const auth = inject(AuthStore);
  const router = inject(Router);
  return next(req).pipe(
    catchError((error: unknown) => {
      if (
        error instanceof HttpErrorResponse &&
        error.status === 401 &&
        !req.url.startsWith('/api/v1/auth/') &&
        auth.isLoggedIn()
      ) {
        auth.clear();
        void router.navigate(['/entrar']);
      }
      return throwError(() => error);
    }),
  );
}
