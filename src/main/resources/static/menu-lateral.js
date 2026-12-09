/*
 * Menu lateral do FindUp (estilo "escuro fixo").
 *
 * Cada página mantém apenas:
 *   <aside class="menu-fixo" id="menu-lateral" aria-label="Menu principal"></aside>
 *   <script src="/menu-lateral.js"></script>
 * logo depois do cabeçalho. Este script monta os itens, marca a página atual
 * e controla a abertura da gaveta em telas estreitas.
 *
 * Para incluir uma página no menu, basta editar a lista ITENS abaixo.
 */
(function () {
  "use strict";

  var menu = document.getElementById("menu-lateral");
  if (!menu) return;

  var ICONES = {
    home: '<path d="M3 11.5 12 4l9 7.5"/><path d="M5.5 10v9.5h13V10"/><path d="M10 19.5v-5h4v5"/>',
    cidade: '<path d="M12 21s-6.5-5.6-6.5-11a6.5 6.5 0 0 1 13 0c0 5.4-6.5 11-6.5 11z"/><circle cx="12" cy="10" r="2.4"/>',
    grafico: '<path d="M4 20h17"/><path d="M6.5 20v-7"/><path d="M12 20V5"/><path d="M17.5 20v-10"/>',
    info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5.5"/><path d="M12 7.6v.1"/>',
    usuario: '<circle cx="12" cy="8.5" r="3.5"/><path d="M5 20c.8-3.6 3.8-5.5 7-5.5s6.2 1.9 7 5.5"/>',
    coracao: '<path d="M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z"/>'
  };

  var ITENS = [
    { rotulo: "Home", href: "/inicio", icone: "home", caminhos: ["/inicio", "/index.html"] },
    { rotulo: "Imóveis por Cidade", href: "/pesquisa", icone: "cidade", caminhos: ["/pesquisa", "/pesquisa.html", "/home", "/tempo-real", "/tempo-real.html"] },
    { rotulo: "Favoritos", href: "/com-estrela", icone: "coracao", caminhos: ["/com-estrela", "/com-estrela.html"] },
    { rotulo: "Cenário Nacional", href: "/cenario-nacional.html", icone: "grafico", caminhos: ["/cenario-nacional.html"] },
    { rotulo: "Sobre o FindUp", href: "/sobre.html", icone: "info", caminhos: ["/sobre.html"] }
  ];

  function svg(icone, tamanho) {
    return '<svg viewBox="0 0 24 24" width="' + tamanho + '" height="' + tamanho +
      '" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' +
      ICONES[icone] + "</svg>";
  }

  var caminhoAtual = (window.location.pathname.replace(/\/+$/, "") || "/").toLowerCase();

  var itensHtml = ITENS.map(function (item) {
    var atual = item.caminhos.indexOf(caminhoAtual) !== -1;
    return '<a href="' + item.href + '"' + (atual ? ' aria-current="page"' : "") + ">" +
      svg(item.icone, 21) + "<span>" + item.rotulo + "</span></a>";
  }).join("");

  menu.innerHTML =
    '<div class="mf-topo">' +
      '<a class="mf-marca" href="/inicio" aria-label="FindUp, início">' +
        '<svg viewBox="0 0 64 64" width="42" height="42" aria-hidden="true">' +
          '<rect width="64" height="64" rx="14" fill="#05264c" stroke="#ffffff33" stroke-width="2"/>' +
          '<path d="M7 29 32 7l25 22H46L32 17 18 30v25H7z" fill="#ffffff"/>' +
          '<path d="M23 51V39l6-3v15zm9 0V32l6-3v22zm9 0V25l6-3v29z" fill="#00d8e9"/>' +
        "</svg>" +
        '<span class="mf-nome"><strong>Find<span>Up</span></strong><small>INTELIGÊNCIA IMOBILIÁRIA</small></span>' +
      "</a>" +
      '<button id="fechar-menu" type="button" aria-label="Fechar menu">×</button>' +
    "</div>" +
    '<div class="mf-rotulo">NAVEGAÇÃO</div>' +
    '<nav class="mf-nav" aria-label="Navegação principal">' + itensHtml + "</nav>" +
    '<div class="mf-conta">' +
      '<div class="mf-usuario">' +
        '<span class="mf-avatar" id="mf-avatar">' + svg("usuario", 19) + "</span>" +
        '<span class="mf-textos">' +
          '<span class="mf-nome-usuario" id="mf-nome-usuario">Visitante</span>' +
          '<span class="mf-sub-usuario" id="mf-sub-usuario">Acesse sua conta</span>' +
        "</span>" +
      "</div>" +
      '<a class="mf-entrar" href="/login" data-auth-action>Entrar</a>' +
    "</div>";

  var botao = document.getElementById("botao-menu");
  var overlay = document.getElementById("menu-overlay");
  var fechar = document.getElementById("fechar-menu");
  var larga = window.matchMedia("(min-width: 1200px)");

  document.body.classList.add("com-menu-fixo");

  function definirEstado(aberto) {
    if (larga.matches) {
      // Em telas largas o menu é sempre visível: não há gaveta nem sobreposição.
      aberto = false;
      menu.classList.remove("open");
      menu.removeAttribute("aria-hidden");
    } else {
      menu.classList.toggle("open", aberto);
      menu.setAttribute("aria-hidden", String(!aberto));
    }
    if (overlay) overlay.hidden = !aberto;
    if (botao) {
      botao.setAttribute("aria-expanded", String(aberto));
      botao.setAttribute("aria-label", aberto ? "Fechar menu" : "Abrir menu");
    }
  }

  function abrirOuFechar(aberto) {
    var estavaAberto = menu.classList.contains("open");
    definirEstado(aberto);
    if (aberto && fechar) fechar.focus();
    if (!aberto && estavaAberto && botao) botao.focus();
  }

  if (botao) botao.addEventListener("click", function () { abrirOuFechar(!menu.classList.contains("open")); });
  if (fechar) fechar.addEventListener("click", function () { abrirOuFechar(false); });
  if (overlay) overlay.addEventListener("click", function () { abrirOuFechar(false); });
  document.addEventListener("keydown", function (evento) {
    if (evento.key === "Escape" && menu.classList.contains("open")) abrirOuFechar(false);
  });

  if (larga.addEventListener) {
    larga.addEventListener("change", function () { definirEstado(false); });
  } else if (larga.addListener) {
    larga.addListener(function () { definirEstado(false); });
  }
  definirEstado(false);

  // Cartão do usuário: mostra quem está conectado (o botão Entrar/Sair é tratado pelo script de acesso da página).
  fetch("/api/usuario", { credentials: "same-origin", cache: "no-store" })
    .then(function (resposta) { return resposta.ok ? resposta.json() : null; })
    .then(function (usuario) {
      if (!usuario || !usuario.autenticado) return;
      var nome = document.getElementById("mf-nome-usuario");
      var sub = document.getElementById("mf-sub-usuario");
      var avatar = document.getElementById("mf-avatar");
      if (nome) nome.textContent = usuario.nome || usuario.email || "Usuário conectado";
      if (sub) sub.textContent = usuario.nome && usuario.email ? usuario.email : "Sessão ativa";
      if (avatar && usuario.foto) {
        var foto = document.createElement("img");
        foto.alt = "";
        foto.referrerPolicy = "no-referrer";
        foto.src = usuario.foto;
        avatar.textContent = "";
        avatar.appendChild(foto);
      }
    })
    .catch(function () { /* sem sessão disponível: mantém o cartão de visitante */ });
})();
