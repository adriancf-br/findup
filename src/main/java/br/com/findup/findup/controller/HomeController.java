
package br.com.findup.findup.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "redirect:/login";
    }

    @GetMapping("/inicio")
    public String inicio() {
        return "forward:/index.html";
    }

    @GetMapping("/login")
    public String login() {
        return "forward:/login.html";
    }

    @GetMapping("/home")
    public String dashboard() {
        return "forward:/pesquisa.html";
    }

    @GetMapping("/pesquisa")
    public String pesquisa() {
        return "forward:/pesquisa.html";
    }

    /** Consulta em tempo real: lê o anúncio de cada imóvel selecionado no site da Caixa. */
    @GetMapping("/tempo-real")
    public String tempoReal() {
        return "forward:/tempo-real.html";
    }

    /** Imóveis marcados com estrela pelo usuário. */
    @GetMapping("/com-estrela")
    public String comEstrela() {
        return "forward:/com-estrela.html";
    }

    /** Rotas antigas: redirecionam para as novas mantendo a query string (links e favoritos do navegador). */
    @GetMapping({"/detalhes", "/detalhes.html"})
    public String detalhes(HttpServletRequest requisicao) {
        return redirecionar("/tempo-real", requisicao);
    }

    @GetMapping({"/favoritos", "/favoritos.html"})
    public String favoritos(HttpServletRequest requisicao) {
        return redirecionar("/com-estrela", requisicao);
    }

    private static String redirecionar(String destino, HttpServletRequest requisicao) {
        String query = requisicao.getQueryString();
        return "redirect:" + destino + (query == null || query.isBlank() ? "" : "?" + query);
    }
}
