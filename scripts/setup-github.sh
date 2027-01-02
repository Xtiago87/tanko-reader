#!/usr/bin/env bash
# Cria labels, milestone "MVP" e as issues iniciais (Fases 0 a 4 + diário).
# Uso: rode na raiz do repo, com o gh autenticado:  bash scripts/setup-github.sh
set -euo pipefail

gh auth status >/dev/null

echo "==> Labels"
label() { gh label create "$1" --color "$2" --description "$3" --force >/dev/null; echo "  $1"; }
label "fase-0-base"     "BFD4F2" "Fase 0 — estrutura do repo"
label "fase-1-design"   "F9D0C4" "Fase 1 — duelo de design"
label "fase-2-fundacao" "C5DEF5" "Fase 2 — projeto Android base"
label "fase-3-motor"    "FEF2C0" "Fase 3 — duelo do motor de renderização"
label "fase-4-features" "D4C5F9" "Fase 4 — features do MVP"
label "biblioteca"      "0E8A16" "Scanner e telas da biblioteca"
label "leitor"          "1D76DB" "Leitor de páginas"
label "config"          "5319E7" "Configurações"
label "duelo"           "B60205" "Vários agentes competindo; só um PR entra"
label "diario"          "FBCA04" "Trabalho do agente Cronista"
label "qa"              "006B75" "Validação visual / QA"
label "dependencias"    "EDEDED" "Atualizações do Dependabot"

echo "==> Milestone MVP"
REPO=$(gh repo view --json nameWithOwner -q .nameWithOwner)
gh api "repos/$REPO/milestones" --jq '.[].title' | grep -qx "MVP" \
  || gh api "repos/$REPO/milestones" -f title="MVP" -f description="TankoReader — leitor de mangá/HQ em PDF baseado em pastas" >/dev/null

echo "==> Issues"
issue() { # titulo, labels, corpo
  local args=(--title "$1" --milestone "MVP" --body "$3")
  [ -n "$2" ] && args+=(--label "$2")
  gh issue create "${args[@]}" >/dev/null
  echo "  $1"
}

PROMPTS="Leia AGENTS.md e docs/FLUXO-DE-PR.md antes de começar. Prompts históricos em docs/historico/PROMPTS-ORCA.md."

# Fase 0
issue "Fase 0 — Estrutura inicial do repositório" "fase-0-base" \
"Criar docs/design/ e docs/diario/ (com READMEs), .gitignore Android/Kotlin e README.md do projeto.
Conferir que AGENTS.md, workflows, template de PR e dependabot estão na main. $PROMPTS"

# Fase 1
for d in "A — Minimalista AMOLED" "B — Editorial papel" "C — Material You"; do
  issue "Fase 1 — Design $d" "fase-1-design,duelo" \
"Gerar os mockups HTML de todas as telas na direção **$d** + design-tokens.md.
Salvar prints em docs/diario/artefatos/fase-1/. $PROMPTS"
done
issue "Fase 1 — Escolher design, refinar e consolidar tokens" "fase-1-design" \
"Humano escolhe a direção vencedora. Refinar com o modo design do Orca, mover para docs/design/,
consolidar docs/design/design-tokens.md e fechar os PRs perdedores sem merge."

# Fase 2
issue "Fase 2 — Projeto Android base" "fase-2-fundacao" \
"Compose + Material 3 + Hilt + Room + DataStore, tema a partir dos tokens, navegação com telas placeholder,
entidades Room iniciais e interface PageRenderer.
Configurar signingConfig de release lendo SIGNING_STORE_FILE, SIGNING_STORE_PASSWORD, SIGNING_KEY_ALIAS e
SIGNING_KEY_PASSWORD de variáveis de ambiente (usado pelo workflow de release). CI deve ficar verde. $PROMPTS"

# Fase 3
issue "Fase 3 — Motor: PdfRenderer do sistema" "fase-3-motor,duelo,leitor" \
"Implementar PageRenderer com android.graphics.pdf.PdfRenderer + leitor mínimo + tela de debug com métricas. $PROMPTS"
issue "Fase 3 — Motor: PDFium" "fase-3-motor,duelo,leitor" \
"Implementar PageRenderer com PDFium (justificar a binding escolhida) + leitor mínimo + tela de debug com métricas. $PROMPTS"
issue "Fase 3 — Comparar motores e decidir" "fase-3-motor" \
"Testar os dois APKs com o mesmo volume no tablet, registrar os números em docs/diario/, fazer merge do vencedor."

# Fase 4
issue "Fase 4 — Scanner da biblioteca" "fase-4-features,biblioteca" \
"Seleção de pastas raiz, varredura com DocumentsContract, classificação agrupador/série/arquivo, ordenação natural,
cache Room, rescan incremental, capas. Testes unitários obrigatórios. Ver AGENTS.md seção 4."
issue "Fase 4 — Telas da biblioteca" "fase-4-features,biblioteca" \
"Seções, continuar lendo, grid de séries, agrupador, capítulos, layout adaptativo 1/2 painéis, estados vazio/erro."
issue "Fase 4 — Leitor completo" "fase-4-features,leitor" \
"UI imersiva, toque nas bordas, controles, encaixe altura/largura, modo vertical, travar orientação,
progresso e próximo capítulo automático. Ver AGENTS.md seção 5."
issue "Fase 4 — Configurações" "fase-4-features,config" \
"Direção padrão por seção, sobrescrita por série, preferências globais."
issue "Fase 4 — QA visual do MVP" "fase-4-features,qa" \
"Rodar o agente QA visual sobre o app completo e comparar com docs/design/. $PROMPTS"

# Diário
for f in 0 1 2 3 4; do
  issue "Diário — Fase $f" "diario" \
"Cronista registra a Fase $f em docs/diario/ quando ela terminar. $PROMPTS"
done

issue "Release v0.1.0 — primeira versão usável" "" \
"Adicionar os secrets de assinatura, criar a tag v0.1.0 e instalar via Releases (ou Obtainium) no celular e no tablet."

echo "Pronto."
