#!/usr/bin/env node
// Validador de spec (SDD): roda os testes ligados a uma spec e mostra, para cada critério de
// aceite (CA-NNN.k) do documento, se há teste e se ele passou.
//
// Uso: scripts/validate-spec.sh 004 [--skip-e2e]
//
// Convenção (ver docs/specs/README.md): o nome de cada teste começa com o id do critério,
// "CA-004.3: ...". Backend: @Tag("spec-004") + @DisplayName. Vitest e Playwright: nome do teste.
import { spawnSync } from 'node:child_process';
import { existsSync, mkdirSync, readFileSync, readdirSync, rmSync } from 'node:fs';
import { join, resolve } from 'node:path';

const root = resolve(import.meta.dirname, '..');
const [specArg, ...flags] = process.argv.slice(2);
if (!/^\d{3}[a-z]?$/.test(specArg ?? '')) {
  console.error('Uso: scripts/validate-spec.sh <NNN> [--skip-e2e]   ex.: scripts/validate-spec.sh 004 ou 004b');
  process.exit(2);
}
const skipE2e = flags.includes('--skip-e2e');
const specFile = readdirSync(join(root, 'docs/specs')).find((f) => f.startsWith(`${specArg}-`) && f.endsWith('.md'));
if (!specFile) {
  console.error(`Spec ${specArg} não encontrada em docs/specs/`);
  process.exit(2);
}

const idPattern = new RegExp(`CA-${specArg}\\.\\d+`, 'g');
const specText = readFileSync(join(root, 'docs/specs', specFile), 'utf8');
// Critério removido fica riscado, "~~CA-004.5~~" (ver README): não precisa de teste.
const removed = new Set([...specText.matchAll(/~~(CA-[\w.]+)~~/g)].map((m) => m[1]));
const criteria = [...new Set(specText.match(idPattern) ?? [])].filter((id) => !removed.has(id));
if (criteria.length === 0) {
  console.error(`Nenhum critério CA-${specArg}.N encontrado em ${specFile}`);
  process.exit(2);
}

const reports = join(root, '.spec-reports', specArg);
rmSync(reports, { recursive: true, force: true });
mkdirSync(reports, { recursive: true });

function run(label, cmd, args, cwd, env = {}) {
  console.log(`\n▶ ${label}`);
  const result = spawnSync(cmd, args, { cwd, stdio: 'inherit', env: { ...process.env, ...env } });
  return result.status ?? 1;
}

/** Lê testcases de relatórios JUnit XML: [{ name, status }]. */
function readJunit(files) {
  const cases = [];
  for (const file of files.filter(existsSync)) {
    const xml = readFileSync(file, 'utf8');
    for (const m of xml.matchAll(/<testcase\b([^>]*?)(\/>|>([\s\S]*?)<\/testcase>)/g)) {
      const name = decode(/\bname="([^"]*)"/.exec(m[1])?.[1] ?? '');
      const body = m[3] ?? '';
      const status = /<(failure|error)\b/.test(body) ? 'falhou' : /<skipped\b/.test(body) ? 'ignorado' : 'passou';
      cases.push({ name, status });
    }
  }
  return cases;
}

const decode = (s) =>
  s.replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&amp;/g, '&');

// 1. Backend: só as classes marcadas com @Tag("spec-NNN").
const surefire = join(root, 'backend/target/surefire-reports');
rmSync(surefire, { recursive: true, force: true });
const backendExit = run('Backend (JUnit, @Tag spec-' + specArg + ')', './mvnw', ['-q', 'test', `-Dgroups=spec-${specArg}`, '-Dsurefire.failIfNoSpecifiedTests=false', '-DfailIfNoTests=false'], join(root, 'backend'));
const backendFiles = existsSync(surefire) ? readdirSync(surefire).filter((f) => f.startsWith('TEST-') && f.endsWith('.xml')).map((f) => join(surefire, f)) : [];

// 2. Frontend, testes unitários (Vitest): só os testes cujo nome tem CA-NNN.
const vitestReport = join(reports, 'vitest.xml');
const vitestExit = run('Frontend unitário (Vitest)', 'npx', ['ng', 'test', '--watch=false', `--filter=CA-${specArg}\\.`, '--reporters=junit', `--output-file=${vitestReport}`], join(root, 'frontend'));

// 3. Telas (Playwright).
const e2eReport = join(reports, 'e2e.xml');
let e2eExit = 0;
if (!skipE2e) {
  e2eExit = run('Telas (Playwright)', 'npx', ['playwright', 'test', '--grep', `CA-${specArg}\\.`, '--pass-with-no-tests', '--reporter=junit'], join(root, 'frontend'), { PLAYWRIGHT_JUNIT_OUTPUT_NAME: e2eReport });
}

const layers = [
  ['backend', readJunit(backendFiles), backendExit],
  ['unitário', readJunit([vitestReport]), vitestExit],
  ...(skipE2e ? [] : [['tela', readJunit([e2eReport]), e2eExit]]),
];

console.log(`\n=== Spec ${specFile}: ${criteria.length} critérios de aceite ===\n`);
let ok = true;
let skipped = 0;
// Com --skip-e2e, os testes de tela não rodam: procura os ids nos arquivos para não marcar "sem teste".
const e2eDir = join(root, 'frontend/e2e');
const e2eSource = skipE2e
  ? readdirSync(e2eDir)
      .filter((f) => f.endsWith('.e2e.ts'))
      .map((f) => readFileSync(join(e2eDir, f), 'utf8'))
      .join('\n')
  : '';
// Falhou sem relatório = os testes nem rodaram (ex.: erro de compilação). Não é "sem teste".
for (const [layer, cases, exit] of layers) {
  if (exit !== 0 && cases.length === 0) {
    console.log(`⚠️  ${layer}: os testes não rodaram (código ${exit}); veja o log acima.`);
    ok = false;
  }
}
for (const id of criteria) {
  const re = new RegExp(`(^|\\W)${id.replace('.', '\\.')}(?!\\d)`);
  const found = layers.flatMap(([layer, cases]) =>
    cases.filter((c) => re.test(c.name)).map((c) => ({ layer, ...c })),
  );
  const hasSkippedE2e = skipE2e && new RegExp(`['"\`]${id.replace('.', '\\.')}:`).test(e2eSource);
  const anyFailed = found.some((c) => c.status !== 'passou');
  const passed = !anyFailed && (found.length > 0 || hasSkippedE2e);
  ok &&= passed;
  if (hasSkippedE2e) {
    skipped++;
  }
  const icon = anyFailed ? '❌' : found.length === 0 && hasSkippedE2e ? '⏭️ ' : passed ? '✅' : '⚪';
  const details = found.map((c) => `${c.layer}: ${c.status}`);
  if (hasSkippedE2e) {
    details.push('tela: pulado');
  }
  const detail = details.length === 0 ? 'sem teste' : details.join(', ');
  console.log(`${icon} ${id}  (${detail})`);
}
if (!ok) {
  console.log('\nSpec NÃO validada.');
} else if (skipped > 0) {
  console.log(`\nSpec validada sem as telas: ${skipped} critério(s) com teste de tela não rodaram (--skip-e2e).`);
} else {
  console.log('\nSpec validada: todos os critérios têm teste e passaram.');
}
process.exit(ok ? 0 : 1);
