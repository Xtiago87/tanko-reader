// Aplica tema (claro/escuro) e seed de cor dinâmica a partir da URL: ?theme=dark&seed=verde
// Sem parâmetro, segue o tema do sistema.
(function () {
  var p = new URLSearchParams(location.search);
  var t = p.get("theme") || (matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light");
  // O leitor é sempre escuro (fundo preto), seja qual for o tema do app.
  if (document.documentElement.hasAttribute("data-reader")) t = "dark";
  document.documentElement.setAttribute("data-theme", t);
  var s = p.get("seed");
  if (s) document.documentElement.setAttribute("data-seed", s);
})();
