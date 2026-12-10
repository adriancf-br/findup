package br.com.findup.findup.service;

import br.com.findup.findup.entity.OrigemEvento;
import br.com.findup.findup.entity.TipoEvento;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Compara duas leituras bem-sucedidas do anúncio de um imóvel. Classe pura (sem Spring).
 * Falhas de leitura (403, timeout, HTML diferente) nunca chegam aqui: o serviço descarta antes.
 */
public final class ComparadorPagina {

    public static final String DISPONIVEL = "DISPONIVEL";
    public static final String ENCERRADA = "ENCERRADA";
    public static final String RETIRADO = "RETIRADO";

    /** Marcos de prazo, em horas antes do encerramento, do maior para o menor. */
    static final int[] MARCOS_HORAS = {48, 24, 2};

    /**
     * Estado do anúncio.
     *
     * @param situacao    DISPONIVEL, ENCERRADA (venda encerrada) ou RETIRADO (não está mais disponível)
     * @param dataEvento  fim do relógio da Venda Online ou data do próximo leilão (horário de Brasília)
     * @param marcoPrazo  menor marco (48, 24 ou 2 h) já cruzado para esta dataEvento; preenchido pelo comparador
     * @param lances      quantidade de lances; null quando não se aplica ou não foi possível ler
     * @param despesas    classificação do AnuncioCaixaParser (CEF_QUITA, COMPRADOR_ATE_10, ...)
     */
    public record EstadoPagina(
            String situacao,
            LocalDateTime dataEvento,
            Integer marcoPrazo,
            Integer lances,
            BigDecimal ultimoLance,
            String despesas
    ) {}

    /** Mudanças encontradas e o estado a gravar no snapshot. */
    public record Resultado(List<MudancaDetectada> mudancas, EstadoPagina estado) {}

    private ComparadorPagina() {
    }

    /**
     * @param anterior estado salvo; null na primeira observação (só cria o snapshot)
     * @param atual    estado lido agora
     * @param agora    horário de Brasília
     */
    public static Resultado comparar(String numero, EstadoPagina anterior, EstadoPagina atual, LocalDateTime agora) {
        boolean mesmoPrazo = anterior != null && Objects.equals(anterior.dataEvento(), atual.dataEvento());

        // Lances não lidos nesta tentativa: mantém o último valor conhecido para o mesmo prazo.
        Integer lances = atual.lances();
        BigDecimal ultimoLance = atual.ultimoLance();
        if (lances == null && mesmoPrazo) {
            lances = anterior.lances();
            ultimoLance = anterior.ultimoLance();
        }

        boolean ativo = DISPONIVEL.equals(atual.situacao());
        Integer marcoAnterior = mesmoPrazo ? anterior.marcoPrazo() : null;
        Integer marcoCruzado = ativo ? marcoCruzado(atual.dataEvento(), agora) : null;
        boolean novoMarco = marcoCruzado != null && (marcoAnterior == null || marcoCruzado < marcoAnterior);
        Integer marco = novoMarco ? marcoCruzado : marcoAnterior;

        EstadoPagina estado = new EstadoPagina(atual.situacao(), atual.dataEvento(), marco,
                lances, ultimoLance, atual.despesas());
        List<MudancaDetectada> mudancas = new ArrayList<>();
        if (anterior == null) return new Resultado(mudancas, estado);

        String prazo = String.valueOf(atual.dataEvento());

        // Venda encerrada ou anúncio retirado
        boolean fimAnterior = ENCERRADA.equals(anterior.situacao()) || RETIRADO.equals(anterior.situacao());
        if (!ativo && !fimAnterior && atual.situacao() != null) {
            String novo = RETIRADO.equals(atual.situacao())
                    ? "Não está mais disponível para venda"
                    : "Venda encerrada";
            mudancas.add(mudanca(numero, TipoEvento.ENCERRADA, "situacao", "Disponível", novo,
                    atual.situacao() + "|" + prazo));
            return new Resultado(mudancas, estado);
        }

        // Disputa: entrou em disputa (0 -> n) ou recebeu lance novo (n -> n+k)
        int lancesAntes = anterior.lances() == null || !mesmoPrazo ? 0 : anterior.lances();
        if (ativo && atual.lances() != null && atual.lances() > lancesAntes) {
            String antes = lancesAntes == 0 ? "Sem lances" : textoLances(lancesAntes, anterior.ultimoLance());
            mudancas.add(mudanca(numero, TipoEvento.DISPUTA, "lances", antes,
                    textoLances(atual.lances(), atual.ultimoLance()), prazo + "|" + atual.lances()));
        }

        // Prazo acabando
        if (novoMarco) {
            mudancas.add(mudanca(numero, TipoEvento.PRAZO, "prazo", null,
                    "Encerra em " + FormatoAlerta.dataHora(atual.dataEvento()) + " (menos de " + marcoCruzado + "h)",
                    prazo + "|" + marcoCruzado));
        }

        // Despesas (IPTU e condomínio)
        String despesasAntes = FormatoAlerta.despesas(anterior.despesas());
        String despesasAgora = FormatoAlerta.despesas(atual.despesas());
        if (despesasAntes != null && despesasAgora != null && !despesasAntes.equals(despesasAgora)) {
            mudancas.add(mudanca(numero, TipoEvento.DESPESAS, "despesas", despesasAntes, despesasAgora,
                    anterior.despesas() + ">" + atual.despesas() + "|" + agora.toLocalDate()));
        }
        return new Resultado(mudancas, estado);
    }

    /** Menor marco (48, 24 ou 2 h) já alcançado antes do encerramento; null fora da janela de 48 h. */
    static Integer marcoCruzado(LocalDateTime dataEvento, LocalDateTime agora) {
        if (dataEvento == null || agora == null || !agora.isBefore(dataEvento)) return null;
        Duration faltam = Duration.between(agora, dataEvento);
        Integer marco = null;
        for (int horas : MARCOS_HORAS) {
            if (faltam.compareTo(Duration.ofHours(horas)) <= 0) marco = horas;
        }
        return marco;
    }

    private static String textoLances(int quantidade, BigDecimal ultimo) {
        String texto = quantidade + (quantidade == 1 ? " lance" : " lances");
        return ultimo == null ? texto : texto + " · maior " + FormatoAlerta.moeda(ultimo);
    }

    private static MudancaDetectada mudanca(String numero, TipoEvento tipo, String campo, String anterior,
                                            String novo, String complementoChave) {
        String chave = String.join("|", numero, tipo.name(), "PAGINA", complementoChave);
        if (chave.length() > 200) chave = chave.substring(0, 200);
        return new MudancaDetectada(tipo, campo, anterior, novo, OrigemEvento.PAGINA, chave);
    }
}
