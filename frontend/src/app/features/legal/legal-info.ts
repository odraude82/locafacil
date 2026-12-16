/**
 * Versão vigente dos termos e da política (spec 012). Ao mudar um texto, atualize a data aqui e em
 * Terms.java, no backend, que grava a versão aceita no cadastro.
 */
export const LEGAL_VERSION = '2026-12-16';

/** Não pode ir para produção: ver "Para publicar" na spec 012. */
const PENDING = '[a definir antes do lançamento]';

/** Dados de quem opera o zéAluguel, usados nas duas páginas (R-012.11). */
export const LEGAL_INFO = {
  companyName: PENDING,
  cnpj: PENDING,
  address: PENDING,
  email: 'contato@zealuguel.com.br',
  /** Por quanto tempo o Neon mantém o histórico do banco. */
  backupRetention: PENDING,
  /** Cláusulas contratuais que autorizam a transferência para os EUA (revisão jurídica). */
  transferBasis: PENDING,
} as const;

export interface LegalSection {
  id: string;
  title: string;
}
