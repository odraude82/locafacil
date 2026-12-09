export interface Pix {
  /** Código "copia e cola" (BR Code). */
  payload: string;
  /** QR Code em SVG, gerado pelo backend a partir do mesmo código. */
  qrCodeSvg: string;
  amount: number;
  pixKey: string;
  pixKeyType: 'CPF' | 'CNPJ' | 'EMAIL' | 'PHONE' | 'RANDOM';
}
