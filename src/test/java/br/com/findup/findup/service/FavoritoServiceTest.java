package br.com.findup.findup.service;

import br.com.findup.findup.entity.Favorito;
import br.com.findup.findup.repository.FavoritoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Regras de "Com estrela" sem subir o Spring: repositório e leitura do CSV são dublês (Mockito). */
@ExtendWith(MockitoExtension.class)
class FavoritoServiceTest {

    private static final String EMAIL = "pessoa@exemplo.com";
    private static final int LIMITE = 10;

    @Mock
    private FavoritoRepository repository;

    @Mock
    private CaixaCsvService caixaCsvService;

    private FavoritoService servico() {
        return new FavoritoService(repository, caixaCsvService, LIMITE);
    }

    @Test
    void recusaNovaEstrelaQuandoOLimiteFoiAtingido() {
        when(repository.findByEmailUsuarioAndNumeroImovel(EMAIL, "8787710707197")).thenReturn(Optional.empty());
        when(repository.countByEmailUsuario(EMAIL)).thenReturn((long) LIMITE);

        assertThatThrownBy(() -> servico().adicionar(EMAIL, "8787710707197"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Você já tem 10 imóveis com estrela. Tire a estrela de algum para marcar outro.");
        verify(repository, never()).save(any());
    }

    @Test
    void imovelQueJaTemEstrelaNaoContaContraOLimite() {
        when(repository.findByEmailUsuarioAndNumeroImovel(EMAIL, "8787710707197")).thenReturn(Optional.of(new Favorito()));

        assertThatCode(() -> servico().adicionar(EMAIL, "8787710707197")).doesNotThrowAnyException();
        verify(repository, never()).countByEmailUsuario(any());
        verify(repository, never()).save(any());
    }
}
