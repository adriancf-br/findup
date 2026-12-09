/*
 * Interpretação dos dados lidos no anúncio da Caixa (resultado de /api/garimpo/investigar).
 * Usado pelas páginas Tempo real e Com estrela. Cada função devolve
 * {txt, cls (bom|atencao|ruim|neutro), titulo (texto completo), ordem (valor para ordenar)}.
 */
(function () {
  "use strict";
  const moeda = v => v == null ? "—" : Number(v).toLocaleString("pt-BR", {style: "currency", currency: "BRL"});
  const moedaInteira = v => v == null ? "—" : "R$ " + Math.round(Number(v)).toLocaleString("pt-BR");
  const dataHora = iso => {
    if (!iso) return "";
    const d = new Date(iso);
    return isNaN(d) ? iso : d.toLocaleString("pt-BR", {day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit"});
  };

  /* ---------- interpretação de cada coluna ---------- */
  function situacao(r) {
    if (r.status !== "INVESTIGADO") return {txt: "Indisponível", cls: "neutro", titulo: r.mensagem || "Não foi possível ler o anúncio.", ordem: 2};
    if (r.situacao === "ENCERRADA") return {txt: "Encerrada", cls: "ruim", titulo: "Venda encerrada em " + (r.encerradaEm || "data não informada"), ordem: 1};
    return {txt: "Disponível", cls: "bom", titulo: "Disponível no site da Caixa", ordem: 0};
  }
  function encerramento(r) {
    if (r.status !== "INVESTIGADO") return {txt: "—", ordem: Infinity};
    if (r.situacao === "ENCERRADA") return {txt: "Encerrada", cls: "ruim", titulo: "Encerrada em " + (r.encerradaEm || ""), ordem: -1};
    if (!r.dataEncerramento) {
      const semPrazo = /compra direta/i.test(r.modalidade || "");
      return {txt: semPrazo ? "Sem prazo" : "—", titulo: semPrazo ? "Venda direta: vale até o imóvel ser vendido" : "Data não informada no anúncio", ordem: 1e15};
    }
    const fim = new Date(r.dataEncerramento + "-03:00");
    const restante = fim - Date.now();
    if (restante <= 0) return {txt: "Encerrada", cls: "ruim", titulo: "Encerrou em " + dataHora(fim), ordem: -1};
    const dias = Math.floor(restante / 86400000);
    const horas = Math.floor((restante % 86400000) / 3600000);
    return {txt: dias + "d " + horas + "h", cls: "atencao", titulo: "Encerra em " + dataHora(fim), ordem: restante};
  }
  function disputa(r) {
    if (r.status !== "INVESTIGADO" || !/venda online/i.test(r.modalidade || "") || r.situacao === "ENCERRADA") return {txt: "—", ordem: -1};
    if (r.lances == null) return {txt: "Não informado", cls: "neutro", titulo: "A Caixa não informou os lances nesta consulta", ordem: -0.5};
    if (r.lances === 0) return {txt: "Sem lances", cls: "bom", ordem: 0};
    const rotulo = r.lances + (r.lances === 1 ? " lance" : " lances");
    return {txt: rotulo + "\nÚltimo: " + moedaInteira(r.ultimoLance), cls: "atencao", titulo: "Em disputa: " + rotulo + ", último de " + moeda(r.ultimoLance), ordem: r.lances};
  }
  function modalidade(r) {
    const m = r.modalidade || "";
    let txt = m || "—";
    if (/compra direta|venda direta/i.test(m)) txt = "Venda direta";
    else if (/venda online/i.test(m)) txt = "Venda online";
    else if (/leil/i.test(m)) txt = r.etapaLeilao ? r.etapaLeilao + "º leilão" : "Leilão";
    else if (/licita/i.test(m)) txt = "Licitação";
    return {txt, titulo: m + (r.dataEncerramento && /leil|licita/i.test(m) ? " · " + dataHora(r.dataEncerramento + "-03:00") : ""), ordem: txt};
  }
  function averbacao(r) {
    const a = r.averbacao || "";
    if (!a) return {txt: "—", ordem: "~"};
    if (/^averbado/i.test(a)) return {txt: a, cls: "bom", ordem: "0" + a};
    if (/tratamento/i.test(a)) return {txt: a, cls: "atencao", ordem: "1" + a};
    return {txt: a, ordem: "2" + a};
  }
  function gravame(r) {
    if (r.status !== "INVESTIGADO" || r.gravame == null) return {txt: "—", ordem: 1};
    if (r.gravame) return {txt: "Consta", cls: "ruim", titulo: r.gravameTexto || "Gravame/penhora/indisponibilidade averbada na matrícula", ordem: 2};
    return {txt: "Não consta", titulo: "O anúncio não informa gravame, penhora ou indisponibilidade averbada na matrícula", ordem: 0};
  }
  function despesas(r) {
    const regras = [r.regraCondominio && "Condomínio: " + r.regraCondominio, r.regraTributos && "Tributos (IPTU): " + r.regraTributos]
      .filter(Boolean).filter((v, i, l) => l.indexOf(v) === i).join("\n");
    switch (r.despesas) {
      case "CEF_QUITA": return {txt: "CEF quita", cls: "bom", titulo: regras, ordem: 0};
      case "COMPRADOR_ATE_10": return {txt: "Comprador até 10%", cls: "atencao", titulo: regras, ordem: 1};
      case "CEF_NAO_PAGA": return {txt: "CEF não paga", cls: "ruim", titulo: regras, ordem: 2};
      default: return {txt: r.status === "INVESTIGADO" ? "Não identificada" : "—", cls: r.status === "INVESTIGADO" ? "neutro" : "", titulo: regras || "Regra não encontrada no anúncio", ordem: 3};
    }
  }
  function pagamento(r) {
    if (r.status !== "INVESTIGADO") return {txt: "—", ordem: -1};
    const formas = [];
    if (r.aceitaFgts) formas.push("FGTS");
    if (r.aceitaFinanciamento) formas.push("Financiamento");
    if (!formas.length) formas.push("Recursos próprios");
    return {txt: formas.join("\n"), cls: "", multilinha: true, ordem: (r.aceitaFgts ? 1 : 0) + (r.aceitaFinanciamento ? 1 : 0)};
  }


  /** Bloco e apartamento a partir do endereço da Caixa (ex.: "N. 955 APTO. 103 BL 09"). */
  function unidade(endereco) {
    const e = String(endereco || "").toUpperCase();
    const partes = [];
    const torre = e.match(/\bTORRE\s*([0-9A-Z]{1,4})\b/);
    const bloco = e.match(/\b(?:BLOCO|BLC|BL)\.?\s*([0-9A-Z]{1,4})\b/);
    const apto = e.match(/\b(?:APARTAMENTO|APTO|APT|AP)\.?\s*(?:N[º°.]?\s*)?(\d{1,5}[A-Z]?)\b/);
    if (torre) partes.push("Torre " + torre[1]);
    if (bloco) partes.push("Bl " + bloco[1]);
    if (apto) partes.push("Ap " + apto[1]);
    return partes.join(" · ");
  }

  /** Rua e número a partir do endereço da Caixa (ex.: "RUA A, N. 160-A, Apto 202, BL 10" -> "RUA A, 160-A"). */
  function enderecoCurto(endereco) {
    const partes = String(endereco || "").split(",").map(p => p.trim()).filter(Boolean);
    if (!partes.length) return "";
    const rua = partes[0];
    const numero = (partes[1] || "").match(/^N[º°.]?\s*(\S+)/i);
    if (!numero) return rua;
    return rua + ", " + (/^S\/?N$/i.test(numero[1]) ? "s/n" : numero[1]);
  }

  /** Coluna Imóvel: nome (condomínio do anúncio ou bairro) com link para a Caixa e, abaixo, rua e número, bloco/apto e bairro. */
  function identificacao(r) {
    const nome = r.nomeImovel || r.bairro || "Imóvel " + (r.numeroImovel || "");
    const detalhes = [enderecoCurto(r.endereco), unidade(r.endereco)];
    if (r.nomeImovel && r.bairro) detalhes.push(r.bairro);
    const link = r.linkCaixa || r.linkAcesso || "";
    return {
      nome,
      complemento: detalhes.filter(Boolean).join(" · "),
      link: /^https:\/\/venda-imoveis\.caixa\.gov\.br\//i.test(link) ? link : "",
      ordem: nome.toLocaleLowerCase("pt-BR")
    };
  }

  /** Preenche uma célula (th/td) com o nome como link para o anúncio e o complemento abaixo. */
  function preencherIdentificacao(celula, id, extra) {
    if (id.link) {
      const a = document.createElement("a");
      a.href = id.link;
      a.target = "_blank";
      a.rel = "noopener noreferrer";
      a.className = "link-imovel link-anuncio-caixa";
      a.title = "Abrir o anúncio no site da Caixa";
      a.textContent = id.nome;
      celula.appendChild(a);
    } else {
      celula.append(id.nome);
    }
    const sub = [id.complemento, extra].filter(Boolean).join(" · ");
    if (sub) {
      const small = document.createElement("small");
      small.textContent = sub;
      celula.appendChild(small);
    }
  }

  window.FindUpAnuncio = {unidade, enderecoCurto, identificacao, gravame, preencherIdentificacao, moeda, moedaInteira, dataHora, situacao, encerramento, disputa, modalidade, averbacao, despesas, pagamento};
})();
