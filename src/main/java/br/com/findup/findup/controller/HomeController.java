
package br.com.findup.findup.controller;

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

    @GetMapping("/detalhes")
    public String detalhes() {
        return "forward:/detalhes.html";
    }

    @GetMapping("/favoritos")
    public String favoritos() {
        return "forward:/favoritos.html";
    }
}
