package br.com.findup.findup.controller;

import br.com.findup.findup.entity.Imovel;
import br.com.findup.findup.service.ImovelService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/imoveis")
@CrossOrigin
public class ImovelController {

    private final ImovelService service;

    public ImovelController(ImovelService service) {
        this.service = service;
    }

    @GetMapping
    public List<Imovel> listar() {
        return service.listarTodos();
    }

    @PostMapping
    public Imovel salvar(@RequestBody Imovel imovel) {
        return service.salvar(imovel);
    }
}