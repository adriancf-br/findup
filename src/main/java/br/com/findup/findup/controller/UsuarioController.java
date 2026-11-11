package br.com.findup.findup.controller;

import br.com.findup.findup.service.UsuarioService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping("/cadastro")
    public String paginaCadastro() {
        return "forward:/cadastro.html";
    }

    @PostMapping("/api/usuarios/cadastro")
    public String cadastrar(
            @RequestParam String nome,
            @RequestParam String email,
            @RequestParam String senha) {

        try {
            usuarioService.cadastrar(nome, email, senha);
            return "redirect:/?cadastro=sucesso";
        } catch (IllegalArgumentException e) {
            return "redirect:/cadastro?erro=email";
        }
    }
}