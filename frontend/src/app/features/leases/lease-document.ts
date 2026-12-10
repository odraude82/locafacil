/** Mesmo limite do backend (spec 004b, R-004b.3). */
export const MAX_PDF_BYTES = 10 * 1024 * 1024;

const PDF_MAGIC = '%PDF-';

/**
 * Confere o arquivo antes de enviar, com as mensagens da API: vazio, acima de 10 MB ou sem o
 * cabeçalho de PDF. Devolve null quando está ok.
 */
export async function pdfFileError(file: Blob): Promise<string | null> {
  if (file.size === 0) {
    return 'Escolha o arquivo do contrato.';
  }
  if (file.size > MAX_PDF_BYTES) {
    return 'O arquivo pode ter até 10 MB.';
  }
  const start = await file.slice(0, PDF_MAGIC.length).text();
  return start === PDF_MAGIC ? null : 'O arquivo precisa ser um PDF.';
}

/** 850 -> "850 bytes"; 1_250_000 -> "1,2 MB". */
export function formatFileSize(bytes: number): string {
  if (bytes < 1024) {
    return `${bytes} bytes`;
  }
  const [value, unit] = bytes < 1024 * 1024 ? [bytes / 1024, 'KB'] : [bytes / 1024 / 1024, 'MB'];
  return `${value.toLocaleString('pt-BR', { maximumFractionDigits: 1 })} ${unit}`;
}
