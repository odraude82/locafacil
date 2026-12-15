import {
  PathKind,
  SchemaPath,
  SchemaPathRules,
  maxLength,
  minLength,
  required,
} from '@angular/forms/signals';

import { toApiError } from '../api-error';

/** Regra única para senha nova: cadastro, redefinição e troca (a mesma do backend). */
export function newPasswordRules<K extends PathKind>(
  path: SchemaPath<string, SchemaPathRules.Supported, K>,
): void {
  required(path, { message: 'Crie uma senha.' });
  minLength(path, 8, { message: 'Use pelo menos 8 caracteres.' });
  maxLength(path, 64, { message: 'Use até 64 caracteres.' });
}

/** Mensagem da API; se o problema for a senha nova (ex.: acentos demais), a mensagem do campo. */
export function newPasswordError(
  error: unknown,
  field: 'password' | 'newPassword' = 'newPassword',
): string {
  const apiError = toApiError(error);
  return apiError.fieldErrors[field] ?? apiError.message;
}
