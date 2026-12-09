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
 *
 * O item "Tempo real" mostra quantos imóveis estão selecionados para a consulta em tempo real.
 * As páginas informam a seleção com window.FindUpMenu.definirSelecaoTempoReal({imoveis, linhas, origem, estado, cidade});
 * ela fica guardada no navegador (localStorage) para o menu de qualquer página.
 *
 * O item "Com estrela" mostra quantos imóveis o usuário conectado marcou com estrela. A contagem vem de
 * /api/favoritos/numeros e acompanha os cliques na estrela pelo evento "findup:estrela" (estrela-findup.js).
 */
(function () {
  "use strict";

  var menu = document.getElementById("menu-lateral");
  if (!menu) return;

  var ICONES = {
    home: '<path d="M3 11.5 12 4l9 7.5"/><path d="M5.5 10v9.5h13V10"/><path d="M10 19.5v-5h4v5"/>',
    calendario: '<rect x="3.5" y="5" width="17" height="15.5" rx="2.5"/><path d="M3.5 10h17"/><path d="M8 3v4"/><path d="M16 3v4"/><path d="M7.5 14h2"/><path d="M11 14h2"/><path d="M14.5 14h2"/>',
    tempoReal: '<circle cx="12" cy="13" r="7.5"/><path d="M12 9v4l2.6 1.8"/><path d="M9.5 2.8h5"/><path d="M19 6l1.3-1.3"/>',
    estrela: '<path d="M12 3.2l2.7 5.6 6.1.8-4.5 4.2 1.1 6.1L12 17l-5.4 2.9 1.1-6.1-4.5-4.2 6.1-.8z"/>',
    grafico: '<path d="M4 20h17"/><path d="M6.5 20v-7"/><path d="M12 20V5"/><path d="M17.5 20v-10"/>',
    info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5.5"/><path d="M12 7.6v.1"/>',
    usuario: '<circle cx="12" cy="8.5" r="3.5"/><path d="M5 20c.8-3.6 3.8-5.5 7-5.5s6.2 1.9 7 5.5"/>'
  };

  var CHAVE_TEMPO_REAL = "findup.tempo-real";

  function lerSelecaoTempoReal() {
    try {
      var dados = JSON.parse(localStorage.getItem(CHAVE_TEMPO_REAL) || "null");
      return dados && Array.isArray(dados.imoveis) ? dados : { imoveis: [] };
    } catch (erro) {
      return { imoveis: [] };
    }
  }

  /** Endereço da consulta em tempo real: números na ordem da tabela, o Nº de cada um e a página de origem. */
  function urlTempoReal(dados) {
    var params = new URLSearchParams();
    params.set("imoveis", (dados.imoveis || []).join(","));
    if (dados.linhas && dados.linhas.length) params.set("linhas", dados.linhas.join(","));
    if (dados.origem) params.set("origem", dados.origem);
    if (dados.estado) params.set("estado", dados.estado);
    if (dados.cidade) params.set("cidade", dados.cidade);
    return "/tempo-real?" + params.toString();
  }

  var ITENS = [
    { rotulo: "Home", href: "/inicio", icone: "home", caminhos: ["/inicio", "/index.html"] },
    { rotulo: "Publicação diária", href: "/pesquisa", icone: "calendario", caminhos: ["/pesquisa", "/pesquisa.html", "/home"] },
    { rotulo: "Tempo real", tempoReal: true, icone: "tempoReal", caminhos: ["/tempo-real", "/tempo-real.html"] },
    { rotulo: "Com estrela", href: "/com-estrela", icone: "estrela", contagem: "mf-estrela-contagem", caminhos: ["/com-estrela", "/com-estrela.html"] },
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
    return '<a href="' + (item.href || "#") + '"' + (atual ? ' aria-current="page"' : "") +
      (item.tempoReal ? ' id="mf-tempo-real"' : "") + ">" +
      svg(item.icone, 21) + "<span>" + item.rotulo + "</span>" +
      (item.tempoReal ? '<b class="mf-contagem" id="mf-tempo-real-contagem" hidden></b>' : "") +
      (item.contagem ? '<b class="mf-contagem mf-contagem-estrela" id="' + item.contagem + '" hidden></b>' : "") + "</a>";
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

  /** Atualiza o item "Tempo real": contagem e link; sem seleção fica desabilitado. */
  function desenharTempoReal() {
    var link = document.getElementById("mf-tempo-real");
    var contagem = document.getElementById("mf-tempo-real-contagem");
    if (!link) return;
    var dados = lerSelecaoTempoReal();
    var total = dados.imoveis.length;
    contagem.textContent = String(total);
    contagem.hidden = total === 0;
    if (total) {
      link.href = urlTempoReal(dados);
      link.removeAttribute("aria-disabled");
      link.removeAttribute("tabindex");
      link.title = total + (total === 1 ? " imóvel selecionado" : " imóveis selecionados") + " para consultar em tempo real";
    } else {
      link.removeAttribute("href");
      link.setAttribute("aria-disabled", "true");
      link.setAttribute("tabindex", "-1");
      link.title = "Selecione imóveis na Publicação diária para consultar em tempo real";
    }
  }

  function definirSelecaoTempoReal(dados) {
    try {
      if (dados && dados.imoveis && dados.imoveis.length) localStorage.setItem(CHAVE_TEMPO_REAL, JSON.stringify(dados));
      else localStorage.removeItem(CHAVE_TEMPO_REAL);
    } catch (erro) { /* armazenamento indisponível */ }
    desenharTempoReal();
  }

  desenharTempoReal();

  /* Contagem do item "Com estrela" */
  var estrelas = null;

  function desenharEstrelas() {
    var contagem = document.getElementById("mf-estrela-contagem");
    if (!contagem) return;
    var total = estrelas ? estrelas.size : 0;
    contagem.textContent = String(total);
    contagem.hidden = total === 0;
    contagem.title = total + (total === 1 ? " imóvel com estrela" : " imóveis com estrela");
  }

  function carregarEstrelas() {
    return fetch("/api/favoritos/numeros", { credentials: "same-origin", cache: "no-store" })
      .then(function (resposta) {
        var json = (resposta.headers.get("content-type") || "").indexOf("json") !== -1;
        return resposta.ok && json ? resposta.json() : [];
      })
      .then(function (numeros) {
        estrelas = new Set(numeros.map(function (n) { return String(n).replace(/[^0-9]/g, ""); }));
        desenharEstrelas();
      })
      .catch(function () { /* sem contagem: segue sem o número */ });
  }

  document.addEventListener("findup:estrela", function (evento) {
    if (!estrelas) return;
    if (evento.detail.marcada) estrelas.add(evento.detail.numero); else estrelas.delete(evento.detail.numero);
    desenharEstrelas();
  });
  // Voltar pelo botão do navegador (bfcache) não recarrega a página: relê a contagem.
  window.addEventListener("pageshow", function (evento) { if (evento.persisted && estrelas) carregarEstrelas(); });
  window.addEventListener("storage", function (evento) { if (evento.key === CHAVE_TEMPO_REAL) desenharTempoReal(); });
  window.FindUpMenu = { definirSelecaoTempoReal: definirSelecaoTempoReal, urlTempoReal: urlTempoReal };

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
      carregarEstrelas();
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
