/* Tema do mockup: abra com #dark para o tema escuro (o index.html usa isso). */
(function () {
  var d = document.documentElement;
  function apply() { d.classList.toggle('dark', location.hash === '#dark'); }
  apply();
  window.addEventListener('hashchange', apply);
})();
