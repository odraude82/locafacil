import { HttpErrorResponse } from '@angular/common/http';

import { toApiError } from './api-error';

describe('toApiError', () => {
  it('reads message, code and field errors from a ProblemDetail', () => {
    const error = new HttpErrorResponse({
      status: 400,
      error: {
        detail: 'Verifique os campos informados.',
        code: 'VALIDATION_ERROR',
        errors: { email: 'E-mail inválido.' },
      },
    });

    expect(toApiError(error)).toEqual({
      message: 'Verifique os campos informados.',
      code: 'VALIDATION_ERROR',
      fieldErrors: { email: 'E-mail inválido.' },
    });
  });

  it('falls back to a generic message when the server is unreachable', () => {
    const error = new HttpErrorResponse({ status: 0, error: new ProgressEvent('error') });

    expect(toApiError(error).message).toContain('Tente de novo');
    expect(toApiError(error).fieldErrors).toEqual({});
  });
});
