/*
 * Sessão do usuário nas páginas Tempo real e Com estrela.
 * Troca o link "Entrar" pelo perfil do usuário e expõe:
 *   window.FindUpSessao  -> Promise com {autenticado, nome, email, foto}
 *   window.FindUpCsrf()  -> Promise com o token CSRF para POST/DELETE
 */
(function () {
  "use strict";

  async function obterCsrf() {
    const resposta = await fetch("/api/csrf", { credentials: "same-origin", cache: "no-store" });
    if (!resposta.ok) throw new Error("Não foi possível validar a sessão.");
    return (await resposta.json()).token;
  }

  async function sair(evento) {
    evento.preventDefault();
    try {
      const token = await obterCsrf();
      const resposta = await fetch("/logout", { method: "POST", credentials: "same-origin", headers: { "X-XSRF-TOKEN": token } });
      if (!resposta.ok) throw new Error("Não foi possível encerrar a sessão.");
      window.location.assign("/");
    } catch (erro) {
      console.error("Erro ao sair:", erro);
      alert("Não foi possível encerrar a sessão. Atualize a página e tente novamente.");
    }
  }

  function mostrarPerfil(usuario) {
    document.querySelectorAll("[data-auth-action]").forEach(function (link) {
      if (!link.classList.contains("login-link")) {
        link.textContent = "Sair";
        link.href = "#sair";
        link.addEventListener("click", sair);
        return;
      }
      const perfil = document.createElement("div");
      perfil.className = "user-profile";
      perfil.title = usuario.nome || usuario.email || "Usuário conectado";
      const foto = document.createElement("img");
      foto.className = "user-avatar";
      foto.alt = "";
      foto.referrerPolicy = "no-referrer";
      if (usuario.foto) foto.src = usuario.foto;
      const email = document.createElement("span");
      email.className = "user-email";
      email.textContent = usuario.email || usuario.nome || "Usuário conectado";
      const botao = document.createElement("button");
      botao.type = "button";
      botao.className = "user-logout";
      botao.textContent = "Sair";
      botao.addEventListener("click", sair);
      perfil.append(foto, email, botao);
      link.replaceWith(perfil);
    });
  }

  function carregarVersao() {
    const versao = document.getElementById("versao-aplicacao");
    const build = document.getElementById("build-aplicacao");
    if (!versao) return;
    fetch("/api/versao", { credentials: "same-origin", cache: "no-store" })
      .then(function (resposta) { if (!resposta.ok) throw new Error("HTTP " + resposta.status); return resposta.json(); })
      .then(function (dados) {
        versao.textContent = "Versão v" + dados.versao;
        if (build) {
          const data = dados.dataBuild && dados.dataBuild !== "indisponível" ? new Date(dados.dataBuild).toLocaleString("pt-BR") : "data indisponível";
          build.textContent = "Build " + data + (dados.commit && dados.commit !== "local" ? " · " + dados.commit.substring(0, 7) : "");
        }
      })
      .catch(function () { versao.textContent = "Versão não disponível"; if (build) build.textContent = ""; });
  }

  carregarVersao();
  window.FindUpCsrf = obterCsrf;
  window.FindUpSessao = fetch("/api/usuario", { credentials: "same-origin", cache: "no-store" })
    .then(function (resposta) { return resposta.ok ? resposta.json() : { autenticado: false }; })
    .catch(function () { return { autenticado: false }; })
    .then(function (usuario) {
      if (usuario && usuario.autenticado) mostrarPerfil(usuario);
      return usuario || { autenticado: false };
    });
})();
