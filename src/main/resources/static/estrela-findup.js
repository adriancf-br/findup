/*
 * Estrela (imóveis "Com estrela") compartilhada pelas páginas Publicação diária, Tempo real e Com estrela.
 * Usa a API /api/favoritos (o nome interno continua "favorito").
 *
 *   FindUpEstrela.carregar()                  -> Promise<Set<string>> com os números marcados com estrela
 *   FindUpEstrela.alternar(numero, marcada)   -> Promise; marca (marcada=false) ou desmarca (marcada=true)
 *   FindUpEstrela.botao(numero, marcada, opcoes)
 *       -> <button> da estrela, que alterna sozinho.
 *          opcoes.podeAlterar(): false cancela o clique (ex.: usuário não conectado)
 *          opcoes.aoAlterar(marcada): chamado depois de salvar
 *   FindUpEstrela.icone(marcada)              -> SVG da estrela
 *   FindUpEstrela.cabecalho(opcoes)           -> <button> do cabeçalho: marca todas as linhas exibidas ou,
 *       se todas já têm estrela, tira de todas (com confirmação).
 *          opcoes.linhas(): [{numero, marcada}] das linhas exibidas
 *          opcoes.podeAlterar(), opcoes.aoAlterar(numero, marcada) e opcoes.aoTerminar()
 *       Depois de redesenhar a tabela, a página chama FindUpEstrela.atualizarCabecalho(botao, linhas).
 *
 * Cada clique salvo dispara o evento "findup:estrela" em document, com detail {numero, marcada}.
 *
 * Limite: até 10 imóveis com estrela por usuário. Quem garante é o servidor (findup.estrela.limite);
 * aqui o limite só evita o clique inútil: ao chegar a 10, as estrelas vazias ficam desabilitadas.
 * A página Com estrela, que não usa carregar(), informa o total com FindUpEstrela.definirTotal(n).
 */
(function () {
  "use strict";

  const LIMITE = 10;
  const MENSAGEM_LIMITE = "Você já tem " + LIMITE + " imóveis com estrela. Tire a estrela de algum para marcar outro.";
  let total = null; // quantos imóveis o usuário tem com estrela; null enquanto não se sabe

  const cheio = () => total != null && total >= LIMITE;

  const TITULO_MARCADA = "Com estrela: você é avisado se for vendido, encerrar ou receber lance. Clique para remover.";
  const TITULO_DESMARCADA = "Marcar com estrela: guarda o imóvel e avisa sobre o que for urgente";

  const CAMINHO = "M12 3.2l2.7 5.6 6.1.8-4.5 4.2 1.1 6.1L12 17l-5.4 2.9 1.1-6.1-4.5-4.2 6.1-.8z";

  function icone(marcada) {
    return '<svg viewBox="0 0 24 24" fill="' + (marcada ? "currentColor" : "none")
      + '" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" aria-hidden="true"><path d="' + CAMINHO + '"/></svg>';
  }

  async function csrf() {
    if (window.FindUpCsrf) return window.FindUpCsrf();
    const resposta = await fetch("/api/csrf", { credentials: "same-origin", cache: "no-store" });
    if (!resposta.ok) throw new Error("Não foi possível validar a sessão.");
    return (await resposta.json()).token;
  }

  async function carregar() {
    const resposta = await fetch("/api/favoritos/numeros", { credentials: "same-origin", cache: "no-store" });
    if (!resposta.ok || !(resposta.headers.get("content-type") || "").includes("json")) return new Set();
    const marcadas = new Set((await resposta.json()).map(n => String(n).replace(/\D/g, "")));
    definirTotal(marcadas.size);
    return marcadas;
  }

  function definirTotal(n) {
    total = n;
    aplicarLimite();
  }

  /** Desabilita (ou volta a habilitar) as estrelas vazias da página conforme o limite. */
  function aplicarLimite() {
    document.querySelectorAll(".botao-estrela[data-estrela]").forEach(b => {
      if (b.getAttribute("aria-pressed") === "true") return;
      b.disabled = cheio();
      b.classList.toggle("no-limite", cheio());
      b.title = cheio() ? "Limite de " + LIMITE + " imóveis com estrela" : TITULO_DESMARCADA;
    });
  }

  async function alternar(numero, marcada) {
    const token = await csrf();
    const resposta = marcada
      ? await fetch("/api/favoritos/" + encodeURIComponent(numero), {
          method: "DELETE", credentials: "same-origin", headers: { "X-XSRF-TOKEN": token } })
      : await fetch("/api/favoritos", {
          method: "POST", credentials: "same-origin",
          headers: { "Content-Type": "application/json", "X-XSRF-TOKEN": token },
          body: JSON.stringify({ numeroImovel: numero }) });
    if (!resposta.ok) {
      const erro = await resposta.json().catch(() => ({}));
      throw new Error(erro.detail || erro.message || "Não foi possível atualizar a estrela (HTTP " + resposta.status + ").");
    }
  }

  function desenhar(botao, marcada) {
    botao.classList.toggle("marcada", marcada);
    botao.setAttribute("aria-pressed", String(marcada));
    botao.setAttribute("aria-label", (marcada ? "Tirar a estrela do imóvel " : "Marcar com estrela o imóvel ") + botao.dataset.estrela);
    botao.title = marcada ? TITULO_MARCADA : TITULO_DESMARCADA;
    botao.innerHTML = icone(marcada);
  }

  function botao(numero, marcada, opcoes) {
    const o = opcoes || {};
    const b = document.createElement("button");
    b.type = "button";
    b.className = "botao-estrela";
    b.dataset.estrela = numero;
    desenhar(b, marcada);
    if (!marcada && cheio()) {
      b.disabled = true;
      b.classList.add("no-limite");
      b.title = "Limite de " + LIMITE + " imóveis com estrela";
    }
    b.addEventListener("click", async () => {
      if (o.podeAlterar && o.podeAlterar() === false) return;
      const atual = b.getAttribute("aria-pressed") === "true";
      b.disabled = true;
      try {
        await alternar(numero, atual);
        desenhar(b, !atual);
        if (o.aoAlterar) o.aoAlterar(!atual);
        // Avisa o resto da página (ex.: contagem "Com estrela" no menu lateral e estrela do cabeçalho).
        avisar(numero, !atual);
      } catch (erro) {
        alert(erro.message || "Não foi possível atualizar a estrela.");
      } finally {
        b.disabled = false;
        aplicarLimite();
      }
    });
    return b;
  }

  function avisar(numero, marcada) {
    if (total != null) definirTotal(Math.max(0, total + (marcada ? 1 : -1)));
    document.dispatchEvent(new CustomEvent("findup:estrela", { detail: { numero: numero, marcada: marcada } }));
  }

  /** Estado do botão do cabeçalho: preenchido quando todas as linhas exibidas têm estrela. */
  function atualizarCabecalho(b, linhas) {
    const todas = linhas.length > 0 && linhas.every(l => l.marcada);
    b.classList.toggle("marcada", todas);
    b.disabled = linhas.length === 0;
    b.setAttribute("aria-pressed", String(todas));
    const acao = todas ? "Tirar a estrela de todos os imóveis exibidos" : "Marcar com estrela todos os imóveis exibidos";
    b.setAttribute("aria-label", acao);
    b.title = acao;
    b.innerHTML = icone(todas);
  }

  function cabecalho(opcoes) {
    const o = opcoes || {};
    const b = document.createElement("button");
    b.type = "button";
    b.className = "botao-estrela botao-estrela-cabecalho";
    atualizarCabecalho(b, []);
    b.addEventListener("click", async () => {
      if (o.podeAlterar && o.podeAlterar() === false) return;
      const linhas = o.linhas();
      if (!linhas.length) return;
      const marcar = !linhas.every(l => l.marcada);
      let alvo = linhas.filter(l => l.marcada !== marcar).map(l => l.numero);
      let foraDoLimite = 0;
      if (marcar && total != null) {
        // Marca na ordem da tabela até completar o limite, como "Todos (até 10)" na seleção.
        const vagas = Math.max(0, LIMITE - total);
        if (!vagas) { alert(MENSAGEM_LIMITE); return; }
        foraDoLimite = Math.max(0, alvo.length - vagas);
        alvo = alvo.slice(0, vagas);
      }
      if (!marcar && !window.confirm("Tirar a estrela de " + alvo.length + (alvo.length === 1 ? " imóvel" : " imóveis")
          + "? Cada um perde a data e o preço de referência usados para mostrar as novidades.")) return;
      b.disabled = true;
      // Um pedido por vez: a ordem fica previsível e o servidor não recebe uma rajada.
      try {
        for (const numero of alvo) {
          await alternar(numero, !marcar);
          if (o.aoAlterar) o.aoAlterar(numero, marcar);
          avisar(numero, marcar);
        }
      } catch (erro) {
        alert(erro.message || "Não foi possível atualizar todas as estrelas.");
      } finally {
        if (o.aoTerminar) o.aoTerminar();
        atualizarCabecalho(b, o.linhas());
      }
      if (foraDoLimite) {
        alert("Marquei " + alvo.length + (alvo.length === 1 ? " imóvel" : " imóveis") + "; " + foraDoLimite
          + (foraDoLimite === 1 ? " ficou" : " ficaram") + " sem estrela porque o limite é de " + LIMITE + " imóveis com estrela.");
      }
    });
    return b;
  }

  window.FindUpEstrela = { carregar, definirTotal, alternar, botao, icone, cabecalho, atualizarCabecalho, LIMITE };
})();
