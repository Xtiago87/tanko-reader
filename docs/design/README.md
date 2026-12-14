# Design

Esta pasta guarda o design **aprovado** do TankoReader. É a referência visual que todos os agentes seguem (AGENTS.md, seção 6).

Design aprovado: direção **AMOLED** (Fase 1, issue #7). Abra [`index.html`](index.html) para ver todas as telas.

Conteúdo:

- **Mockups HTML aprovados** — as telas escolhidas (biblioteca no celular e no tablet, detalhe da série, leitor, configurações), em arquivos `.html` abertos direto no navegador.
- **`design-tokens.md`** — **fonte única do tema**: cores (claro e escuro), tipografia, espaçamentos, raios, elevações, componentes e navegação, já mapeados para o tema Material 3 do app.
- **`assets/`** — CSS compartilhado dos mockups (espelha os tokens) e o placeholder de página.

Regras:

- Só entra aqui o que foi aprovado. Propostas e variações descartadas ficam registradas no diário (`docs/diario/`), não aqui.
- Qualquer mudança visual posterior atualiza primeiro os arquivos desta pasta, depois o código.
