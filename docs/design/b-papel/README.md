# Direção B — Papel

Proposta de design da Fase 1 (issue #5). **Não aprovada ainda** — concorre com as direções A e C (issue #7 escolhe).

Abra `index.html` no navegador para ver todas as telas lado a lado (botão Claro/Escuro no topo).
Cada tela também abre sozinha; acrescente `#dark` na URL para o tema escuro.

## Ideia

Uma **estante de livraria**: fundo de papel quente, títulos em serifa (Fraunces), texto em Source Sans 3,
capas pousadas em prateleiras e seções numeradas como num índice de revista ("I. Mangá", "II. HQ").
O acento é um vermelhão de carimbo (hanko); o azul-tinta marca HQ/esquerda → direita.
O leitor sai do caminho: preto puro, controles em tinta quente translúcida.

## Telas

| Arquivo | Tela | Tamanho |
|---|---|---|
| `01-biblioteca-celular.html` | Biblioteca, continuar lendo, grade de séries | 412×915 |
| `02a-biblioteca-tablet-retrato.html` | Biblioteca, 1 painel, 5 colunas (medium) | 800×1280 |
| `02b-biblioteca-tablet-paisagem.html` | Séries \| capítulos (expanded) | 1280×800 |
| `03-serie.html` | Série: capítulos lido/lendo/novo + continuar | 412×915 |
| `04-agrupador.html` | Demolidor com arcos (lombadas + cartões) | 412×915 |
| `05-leitor-limpo.html` | Página sem UI | 412×915 |
| `06-leitor-controles.html` | Controles: título, slider RTL, próximo cap. 48, atalhos | 412×915 |
| `07-config-leitura.html` | Bottom sheet de ajustes de leitura | 412×915 |
| `08-onboarding.html` | Escolher pastas raiz | 412×915 |
| `09a-estado-vazio.html` | Biblioteca vazia | 412×915 |
| `09b-estado-erro-pdf.html` | Erro ao abrir PDF | 412×915 |

Base compartilhada: `papel.css` (tokens + componentes) e `papel.js` (só alterna o tema pelo `#dark`).
Tokens prontos para Compose: `design-tokens.md`.

## Decisões de UX nos mockups

- **Rótulo do capítulo = nome do arquivo** ("cap 47"), sem inventar títulos — é o que o scanner tem.
- **Estado do capítulo nunca só por cor:** lido = ✓ + tinta apagada; lendo = barra lateral + selo + mini progresso; novo = círculo vazado.
- **Agrupador** mostra a "prateleira de lombadas" (um traço por volume) para dar o progresso do conjunto de relance.
- **Slider em RTL** cresce da direita para a esquerda, com "21 … 1"; botão de próximo aponta para a esquerda.
- **Ajustes do leitor** dizem onde são salvos ("Salvos para Kaiju · padrão de Mangá") e permitem voltar ao padrão da seção.
- **Erro de PDF** não prende o usuário: "Pular para cap. 50" é a ação principal.

## Textos dos estados de erro (variações para o 09b)

| Causa | Selo | Texto |
|---|---|---|
| Corrompido / incompleto | CORROMPIDO | O arquivo parece estar corrompido ou incompleto. Seu progresso no resto da série continua salvo. |
| Protegido por senha | COM SENHA | Este PDF está protegido por senha, e o TankoReader ainda não abre arquivos protegidos. |
| Grande demais / sem memória | MUITO GRANDE | Este arquivo é grande demais para abrir neste aparelho agora. Feche outros apps e tente de novo. |
| Arquivo sumiu | NÃO ENCONTRADO | O arquivo foi movido ou apagado. A estante vai se atualizar na próxima varredura. |

## Pontos em aberto

- **Cor dinâmica (Material You):** a identidade depende da paleta fixa; sugestão é deixar desligada por padrão com opção nas configurações.
- **"Ajustar à altura" no celular em pé:** com página de mangá (~0,7) numa tela de ~0,45, a página inteira já é limitada pela largura. O mockup 05 mostra a página inteira (contain). Falta definir se "altura" no celular deve cortar as laterais (com pan) ou se equivale a "tela inteira".
- Fontes embutidas no APK (Fraunces + Source Sans 3 variáveis ≈ 1,1 MB juntas, estimativa).
