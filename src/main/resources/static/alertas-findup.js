/*
 * Estrela com alertas: o que é comum às páginas.
 *
 *   FindUpAlertas.etiqueta(tipo)        -> <span> com o nome curto do tipo (Lance, Prazo, Preço...) e a cor dele
 *   FindUpAlertas.iconeSino(nivel)      -> SVG do sino: preenchido (TODAS), contorno (URGENTES), riscado (NENHUM)
 *   FindUpAlertas.textoNivel(nivel)     -> "Só urgentes (padrão)", "Todas as mudanças", "Nenhum: só guardar"
 *   FindUpAlertas.quando(iso)           -> "Hoje 20:15", "Ontem 07:45" ou "08/12 16:02" (horário de Brasília)
 *   FindUpAlertas.detalhe(evento)       -> "antes → depois"
 *
 * Também coloca o sino de notificações no topo (.topbar) para quem está conectado: badge com as não lidas,
 * atualizado ao abrir a página e a cada 2 minutos; o painel lista as notificações e, ao clicar numa,
 * marca como lida e abre o imóvel na página Com estrela com o histórico aberto.
 */
(function () {
  "use strict";

  const ROTULOS = {DISPUTA: "Lance", PRAZO: "Prazo", ENCERRADA: "Encerrada", PRECO: "Preço",
    MODALIDADE: "Modalidade", PAGAMENTO: "Pagamento", DESPESAS: "Despesas", OUTRO: "Outros"};
  const NIVEIS = {URGENTES: "Só urgentes (padrão)", TODAS: "Todas as mudanças", NENHUM: "Nenhum: só guardar"};
  const FUSO = "America/Sao_Paulo";
  const ATUALIZAR_MS = 2 * 60 * 1000;
  const SINO = "M6 8a6 6 0 0 1 12 0c0 7 3 8 3 8H3s3-1 3-8z";

  function etiqueta(tipo) {
    const span = document.createElement("span");
    span.className = "etiqueta-alerta tipo-" + tipo;
    span.textContent = ROTULOS[tipo] || "Outros";
    return span;
  }

  function iconeSino(nivel) {
    const cheio = nivel === "TODAS";
    return '<svg viewBox="0 0 24 24" fill="' + (cheio ? "currentColor" : "none") + '" stroke="currentColor" stroke-width="1.8"'
      + ' stroke-linejoin="round" aria-hidden="true"><path d="' + SINO + '"/><path d="M10 20a2 2 0 0 0 4 0" fill="none"/>'
      + (nivel === "NENHUM" ? '<path d="M3 3l18 18" stroke-width="2"/>' : "") + "</svg>";
  }

  const textoNivel = nivel => NIVEIS[nivel] || NIVEIS.URGENTES;

  const diaBrasilia = data => data.toLocaleDateString("pt-BR", {timeZone: FUSO});

  function quando(iso) {
    if (!iso) return "";
    const data = new Date(iso);
    const hora = data.toLocaleTimeString("pt-BR", {timeZone: FUSO, hour: "2-digit", minute: "2-digit"});
    const hoje = new Date();
    const ontem = new Date(hoje.getTime() - 24 * 60 * 60 * 1000);
    if (diaBrasilia(data) === diaBrasilia(hoje)) return "Hoje " + hora;
    if (diaBrasilia(data) === diaBrasilia(ontem)) return "Ontem " + hora;
    return data.toLocaleDateString("pt-BR", {timeZone: FUSO, day: "2-digit", month: "2-digit"}) + " " + hora;
  }

  function detalhe(evento) {
    if (!evento) return "";
    if (evento.valorAnterior && evento.valorNovo) return evento.valorAnterior + " → " + evento.valorNovo;
    return evento.valorNovo || evento.valorAnterior || "";
  }

  async function csrf() {
    if (window.FindUpCsrf) return window.FindUpCsrf();
    const resposta = await fetch("/api/csrf", {credentials: "same-origin", cache: "no-store"});
    return (await resposta.json()).token;
  }

  async function marcarLidas(corpo) {
    const token = await csrf();
    await fetch("/api/notificacoes/lidas", {
      method: "POST", credentials: "same-origin",
      headers: {"Content-Type": "application/json", "X-XSRF-TOKEN": token},
      body: JSON.stringify(corpo)
    });
  }

  /* ---------- Sino do topo ---------- */

  function montarSino(topbar) {
    const caixa = document.createElement("div");
    caixa.className = "sino-topo";
    caixa.innerHTML =
      '<button type="button" class="sino-botao" aria-haspopup="dialog" aria-expanded="false" aria-label="Notificações">'
      + '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="' + SINO + 'M10 20a2 2 0 0 0 4 0"/></svg>'
      + '<span class="sino-badge" hidden></span></button>'
      + '<div class="sino-painel" role="dialog" aria-label="Notificações" hidden>'
      + '<div class="sino-painel-topo"><b>Notificações</b><button type="button" class="sino-ler-todas">Marcar todas como lidas</button></div>'
      + '<ul class="sino-lista"></ul>'
      + '<div class="sino-rodape"><a href="/com-estrela">Ver imóveis com estrela</a></div></div>';
    const ancora = topbar.querySelector("[data-auth-action], .user-profile");
    if (ancora) topbar.insertBefore(caixa, ancora); else topbar.appendChild(caixa);

    const botao = caixa.querySelector(".sino-botao");
    const badge = caixa.querySelector(".sino-badge");
    const painel = caixa.querySelector(".sino-painel");
    const lista = caixa.querySelector(".sino-lista");

    async function atualizarBadge() {
      try {
        const resposta = await fetch("/api/notificacoes/nao-lidas/total", {credentials: "same-origin", cache: "no-store"});
        if (!resposta.ok) return;
        const total = (await resposta.json()).total || 0;
        badge.textContent = total > 99 ? "99+" : String(total);
        badge.hidden = total === 0;
        botao.setAttribute("aria-label", "Notificações (" + total + (total === 1 ? " não lida)" : " não lidas)"));
      } catch (erro) { /* sem rede: tenta de novo no próximo ciclo */ }
    }

    function item(n) {
      const li = document.createElement("li");
      const b = document.createElement("button");
      b.type = "button";
      b.className = "sino-item" + (n.lida ? "" : " nao-lida");
      const ponto = document.createElement("span");
      ponto.className = "sino-ponto";
      const texto = document.createElement("span");
      texto.className = "sino-texto";
      const linha1 = document.createElement("span");
      linha1.className = "sino-linha1";
      const nome = document.createElement("b");
      nome.textContent = n.bairro ? n.bairro + (n.cidade ? " · " + n.cidade : "") : "Imóvel " + n.numeroImovel;
      linha1.append(etiqueta(n.evento.tipo), nome);
      const titulo = document.createElement("span");
      titulo.textContent = n.evento.titulo;
      const det = document.createElement("span");
      det.className = "sino-detalhe";
      det.textContent = detalhe(n.evento);
      const hora = document.createElement("span");
      hora.className = "sino-quando";
      hora.textContent = quando(n.evento.detectadoEm);
      texto.append(linha1, titulo, det, hora);
      b.append(ponto, texto);
      b.addEventListener("click", async () => {
        if (!n.lida) { try { await marcarLidas({ids: [n.id]}); } catch (erro) { /* abre mesmo assim */ } }
        window.location.assign("/com-estrela?imovel=" + encodeURIComponent(n.numeroImovel) + "#historico");
      });
      li.appendChild(b);
      return li;
    }

    async function carregarLista() {
      lista.innerHTML = '<li class="sino-vazio">Carregando…</li>';
      try {
        const resposta = await fetch("/api/notificacoes?limite=30", {credentials: "same-origin", cache: "no-store"});
        if (!resposta.ok) throw new Error("HTTP " + resposta.status);
        const notificacoes = await resposta.json();
        lista.replaceChildren();
        if (!notificacoes.length) {
          lista.innerHTML = '<li class="sino-vazio">Nenhuma notificação ainda. Você é avisado aqui quando um imóvel com estrela mudar.</li>';
          return;
        }
        notificacoes.forEach(n => lista.appendChild(item(n)));
      } catch (erro) {
        lista.innerHTML = '<li class="sino-vazio">Não foi possível carregar as notificações agora.</li>';
      }
    }

    function abrir(aberto) {
      painel.hidden = !aberto;
      botao.setAttribute("aria-expanded", String(aberto));
      if (aberto) carregarLista();
    }

    botao.addEventListener("click", () => abrir(painel.hidden));
    caixa.querySelector(".sino-ler-todas").addEventListener("click", async () => {
      try { await marcarLidas({todas: true}); } catch (erro) { return; }
      lista.querySelectorAll(".nao-lida").forEach(el => el.classList.remove("nao-lida"));
      atualizarBadge();
    });
    document.addEventListener("click", evento => { if (!painel.hidden && !caixa.contains(evento.target)) abrir(false); });
    painel.addEventListener("keydown", evento => { if (evento.key === "Escape") { abrir(false); botao.focus(); } });

    atualizarBadge();
    setInterval(atualizarBadge, ATUALIZAR_MS);
    window.FindUpAlertas.atualizarBadge = atualizarBadge;
  }

  async function iniciar() {
    const topbar = document.querySelector(".topbar");
    if (!topbar) return;
    try {
      const resposta = await fetch("/api/usuario", {credentials: "same-origin", cache: "no-store"});
      const usuario = resposta.ok ? await resposta.json() : null;
      if (usuario && usuario.autenticado) montarSino(topbar); // visitante não vê o sino
    } catch (erro) { /* sem sino */ }
  }

  window.FindUpAlertas = {etiqueta, iconeSino, textoNivel, quando, detalhe, atualizarBadge: function () {}};
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", iniciar); else iniciar();
})();
