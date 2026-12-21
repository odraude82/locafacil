/**
 * Versão vigente dos termos e da política (spec 012). Ao mudar um texto, atualize a data aqui e em
 * Terms.java, no backend, que grava a versão aceita no cadastro.
 */
export const LEGAL_VERSION = '2026-12-21';

/** Não pode ir para produção: ver "Para publicar" na spec 012. */
const PENDING = '[a definir antes do lançamento]';

/**
 * Dados de quem opera o zéAluguel, usados nas duas páginas (R-012.11). Nome, CPF/CNPJ e endereço
 * ficam de fora até o CNPJ existir: ver "Para publicar" na spec 012.
 */
export const LEGAL_INFO = {
  email: 'contato@zealuguel.com.br',
  /** Por quanto tempo o Neon mantém o histórico do banco (History window do projeto de produção). */
  backupRetention: '6 horas',
  /** Cláusulas contratuais que autorizam a transferência para os EUA (revisão jurídica). */
  transferBasis: PENDING,
} as const;

export interface LegalSection {
  id: string;
  title: string;
}
