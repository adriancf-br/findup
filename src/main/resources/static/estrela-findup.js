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
 */
(function () {
  "use strict";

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
    return new Set((await resposta.json()).map(n => String(n).replace(/\D/g, "")));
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
      throw new Error(erro.message || "Não foi possível atualizar a estrela (HTTP " + resposta.status + ").");
    }
  }

  function desenhar(botao, marcada) {
    botao.classList.toggle("marcada", marcada);
    botao.setAttribute("aria-pressed", String(marcada));
    botao.setAttribute("aria-label", (marcada ? "Tirar a estrela do imóvel " : "Marcar com estrela o imóvel ") + botao.dataset.estrela);
    botao.title = marcada ? "Com estrela" : "Sem estrela";
    botao.innerHTML = icone(marcada);
  }

  function botao(numero, marcada, opcoes) {
    const o = opcoes || {};
    const b = document.createElement("button");
    b.type = "button";
    b.className = "botao-estrela";
    b.dataset.estrela = numero;
    desenhar(b, marcada);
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
      }
    });
    return b;
  }

  function avisar(numero, marcada) {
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
      const alvo = linhas.filter(l => l.marcada !== marcar).map(l => l.numero);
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
    });
    return b;
  }

  window.FindUpEstrela = { carregar, alternar, botao, icone, cabecalho, atualizarCabecalho };
})();
