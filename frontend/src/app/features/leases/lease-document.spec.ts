import { MAX_PDF_BYTES, formatFileSize, pdfFileError } from './lease-document';

function file(content: string | Uint8Array<ArrayBuffer>): Blob {
  return new Blob([content]);
}

describe('pdfFileError', () => {
  it('aceita arquivo que começa com %PDF-', async () => {
    expect(await pdfFileError(file('%PDF-1.7\n...'))).toBeNull();
  });

  it('recusa arquivo vazio, que não é PDF ou acima de 10 MB', async () => {
    expect(await pdfFileError(file(''))).toBe('Escolha o arquivo do contrato.');
    expect(await pdfFileError(file('não sou PDF'))).toBe('O arquivo precisa ser um PDF.');
    const big = new Uint8Array(MAX_PDF_BYTES + 1);
    big.set(new TextEncoder().encode('%PDF-'));
    expect(await pdfFileError(file(big))).toBe('O arquivo pode ter até 10 MB.');
  });

  it('aceita exatamente 10 MB', async () => {
    const limit = new Uint8Array(MAX_PDF_BYTES);
    limit.set(new TextEncoder().encode('%PDF-'));
    expect(await pdfFileError(file(limit))).toBeNull();
  });
});

describe('formatFileSize', () => {
  it('mostra bytes, KB ou MB com uma casa', () => {
    expect(formatFileSize(850)).toBe('850 bytes');
    expect(formatFileSize(2048)).toBe('2 KB');
    expect(formatFileSize(1_258_291)).toBe('1,2 MB');
  });
});
