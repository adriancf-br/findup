package br.com.findup.findup.controller;

import br.com.findup.findup.config.UsuarioAtual;
import br.com.findup.findup.dto.EventoImovelDTO;
import br.com.findup.findup.dto.NotificacaoDTO;
import br.com.findup.findup.entity.Favorito;
import br.com.findup.findup.repository.FavoritoRepository;
import br.com.findup.findup.service.NotificacaoService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Sino do topo: notificações do usuário conectado. */
@RestController
@RequestMapping("/api/notificacoes")
public class NotificacaoController {

    private final NotificacaoService notificacaoService;
    private final FavoritoRepository favoritoRepository;

    public NotificacaoController(NotificacaoService notificacaoService, FavoritoRepository favoritoRepository) {
        this.notificacaoService = notificacaoService;
        this.favoritoRepository = favoritoRepository;
    }

    @GetMapping
    public List<NotificacaoDTO> listar(@RequestParam(defaultValue = "30") int limite) {
        String email = UsuarioAtual.exigirEmail();
        // Nome do imóvel: bairro e cidade guardados na estrela (se a estrela foi tirada, fica só o número).
        Map<String, Favorito> estrelas = favoritoRepository.findByEmailUsuarioOrderByCriadoEmDesc(email).stream()
                .collect(Collectors.toMap(Favorito::getNumeroImovel, Function.identity(), (a, b) -> a));
        return notificacaoService.listar(email, limite).stream().map(n -> {
            String numero = n.getEvento().getNumeroImovel();
            Favorito f = estrelas.get(numero);
            return new NotificacaoDTO(n.getId(), n.isLida(), n.getCriadaEm().toString(), numero,
                    f == null ? null : f.getBairro(), f == null ? null : f.getCidade(), f == null ? null : f.getUf(),
                    EventoImovelDTO.de(n.getEvento()));
        }).toList();
    }

    @GetMapping("/nao-lidas/total")
    public Map<String, Long> totalNaoLidas() {
        return Map.of("total", notificacaoService.contarNaoLidas(UsuarioAtual.exigirEmail()));
    }

    /** Corpo: {"ids": [1, 2]} ou {"todas": true}. */
    @PostMapping("/lidas")
    public Map<String, Integer> marcarLidas(@RequestBody RequisicaoLidas requisicao) {
        String email = UsuarioAtual.exigirEmail();
        int marcadas = notificacaoService.marcarLidas(email,
                requisicao == null ? null : requisicao.ids(),
                requisicao != null && Boolean.TRUE.equals(requisicao.todas()));
        return Map.of("marcadas", marcadas);
    }

    public record RequisicaoLidas(List<Long> ids, Boolean todas) {}
}
