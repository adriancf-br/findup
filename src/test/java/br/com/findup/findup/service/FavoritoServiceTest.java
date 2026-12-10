package br.com.findup.findup.service;

import br.com.findup.findup.config.AlertasProperties;
import br.com.findup.findup.dto.ResumoImovelCaixa;
import br.com.findup.findup.entity.Favorito;
import br.com.findup.findup.entity.ImovelSnapshot;
import br.com.findup.findup.entity.NivelAlerta;
import br.com.findup.findup.repository.FavoritoRepository;
import br.com.findup.findup.repository.ImovelEventoRepository;
import br.com.findup.findup.repository.ImovelSnapshotRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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

    @Mock
    private ImovelSnapshotRepository snapshotRepository;

    @Mock
    private ImovelEventoRepository eventoRepository;

    @Mock
    private AlertaCsvService alertaCsvService;

    private FavoritoService servico() {
        AlertasProperties alertas = new AlertasProperties(1_800_000, 0, 40, 0, 3, 14_400_000, 5, 0.9);
        return new FavoritoService(repository, caixaCsvService, snapshotRepository, eventoRepository,
                alertaCsvService, alertas, LIMITE);
    }

    private static Favorito estrela(NivelAlerta nivel) {
        Favorito f = new Favorito();
        f.setEmailUsuario(EMAIL);
        f.setNumeroImovel("8787710707197");
        f.setNivelAlerta(nivel);
        return f;
    }

    @Test
    void recusaSextoImovelEmTodasAsMudancas() {
        when(repository.findByEmailUsuarioAndNumeroImovel(EMAIL, "8787710707197"))
                .thenReturn(Optional.of(estrela(NivelAlerta.URGENTES)));
        when(repository.countByEmailUsuarioAndNivelAlerta(EMAIL, NivelAlerta.TODAS)).thenReturn(5L);

        assertThatThrownBy(() -> servico().alterarNivel(EMAIL, "8787710707197", NivelAlerta.TODAS))
                .isInstanceOf(FavoritoService.LimiteExcedidoException.class)
                .hasMessageContaining("até 5 imóveis");
        verify(repository, never()).save(any());
    }

    @Test
    void baixarONivelNaoConsultaOLimite() {
        Favorito favorito = estrela(NivelAlerta.TODAS);
        when(repository.findByEmailUsuarioAndNumeroImovel(EMAIL, "8787710707197")).thenReturn(Optional.of(favorito));

        servico().alterarNivel(EMAIL, "8787710707197", NivelAlerta.NENHUM);

        verify(repository, never()).countByEmailUsuarioAndNivelAlerta(any(), any());
        verify(repository).save(favorito);
    }

    @Test
    void nivelDeImovelSemEstrelaDa404() {
        when(repository.findByEmailUsuarioAndNumeroImovel(EMAIL, "123")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servico().alterarNivel(EMAIL, "123", NivelAlerta.TODAS))
                .isInstanceOf(FavoritoService.EstrelaNaoEncontradaException.class);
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

    @Test
    void falhaAoMontarUmImovelNaoDerrubaALista() throws Exception {
        Favorito bom = estrela(NivelAlerta.URGENTES);
        Favorito ruim = estrela(NivelAlerta.URGENTES);
        ruim.setNumeroImovel("1111111111111");
        when(repository.findByEmailUsuarioOrderByCriadoEmDesc(EMAIL)).thenReturn(List.of(bom, ruim));
        when(caixaCsvService.buscarResumos(any())).thenReturn(Map.of("8787710707197", new ResumoImovelCaixa(
                "8787710707197", "PR", "LONDRINA", "CENTRO", "RUA A, 1", null, null, null, "Venda Online", null, null, null)));
        ImovelSnapshot lido = new ImovelSnapshot("8787710707197");
        lido.setSituacaoPagina("DISPONIVEL");
        ImovelSnapshot quebrado = mock(ImovelSnapshot.class);
        when(quebrado.getNumeroImovel()).thenReturn("1111111111111");
        when(quebrado.getSituacaoPagina()).thenThrow(new IllegalStateException("dado inesperado"));
        when(snapshotRepository.findAllById(any())).thenReturn(List.of(lido, quebrado));
        when(eventoRepository.listarDosImoveis(any())).thenReturn(List.of());

        List<FavoritoService.FavoritoDTO> lista = servico().listar(EMAIL);

        assertThat(lista).hasSize(2);
        assertThat(lista.get(0).situacao()).isEqualTo("DISPONIVEL");
        assertThat(lista.get(0).naListaAtual()).isTrue();
        // só o imóvel com problema sai reduzido: sem dados do anúncio ("Não consultado ainda" na página)
        assertThat(lista.get(1).numeroImovel()).isEqualTo("1111111111111");
        assertThat(lista.get(1).situacao()).isNull();
        assertThat(lista.get(1).paginaConsultadaEm()).isNull();
    }
}
