(function carregarDatasBaseCaixa() {
  const geracao = document.getElementById("data-geracao-caixa");
  const captura = document.getElementById("data-captura-caixa");
  if (!geracao || !captura) return;

  fetch("/api/caixa/indicadores", {
    credentials: "same-origin",
    cache: "no-store"
  })
    .then(resposta => {
      if (!resposta.ok) throw new Error("HTTP " + resposta.status);
      return resposta.json();
    })
    .then(dados => {
      geracao.textContent = "Caixa gerada em: " + (dados.dataPublicacao || "não informada");
      captura.textContent = "Capturada em: " + (dados.dataCaptura || "não informada");
    })
    .catch(erro => {
      geracao.textContent = "Data de geração indisponível";
      captura.textContent = "Data de captura indisponível";
      console.warn("Não foi possível carregar as datas da base Caixa:", erro);
    });
})();
