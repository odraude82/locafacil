import { HttpErrorResponse } from '@angular/common/http';

/** Erro devolvido pela API no formato ProblemDetail (RFC 9457). */
export interface ApiError {
  message: string;
  code?: string;
  fieldErrors: Record<string, string>;
}

const FALLBACK_MESSAGE = 'Não foi possível concluir agora. Tente de novo em instantes.';

export function toApiError(error: unknown): ApiError {
  if (error instanceof HttpErrorResponse && error.error && typeof error.error === 'object') {
    const body = error.error as { detail?: unknown; code?: unknown; errors?: unknown };
    return {
      message: typeof body.detail === 'string' ? body.detail : FALLBACK_MESSAGE,
      code: typeof body.code === 'string' ? body.code : undefined,
      fieldErrors: isStringRecord(body.errors) ? body.errors : {},
    };
  }
  return { message: FALLBACK_MESSAGE, fieldErrors: {} };
}

function isStringRecord(value: unknown): value is Record<string, string> {
  return (
    typeof value === 'object' &&
    value !== null &&
    Object.values(value).every((v) => typeof v === 'string')
  );
}
