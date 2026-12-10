package br.com.findup.findup.dto;

import br.com.findup.findup.entity.ImovelEvento;

import java.text.Normalizer;
import java.util.Locale;

/** Um item do histórico do imóvel, com o título já pronto para a interface. */
public record EventoImovelDTO(
        Long id,
        String numeroImovel,
        String tipo,
        String prioridade,
        String campo,
        String titulo,
        String valorAnterior,
        String valorNovo,
        String origem,
        String detectadoEm
) {

    public static EventoImovelDTO de(ImovelEvento e) {
        return new EventoImovelDTO(e.getId(), e.getNumeroImovel(), e.getTipo().name(), e.getPrioridade().name(),
                e.getCampo(), titulo(e), e.getValorAnterior(), e.getValorNovo(), e.getOrigem().name(),
                e.getDetectadoEm() == null ? null : e.getDetectadoEm().toString());
    }

    static String titulo(ImovelEvento e) {
        String campo = e.getCampo() == null ? "" : e.getCampo();
        return switch (e.getTipo()) {
            case DISPUTA -> "Sem lances".equals(e.getValorAnterior()) ? "Entrou em disputa" : "Novo lance";
            case PRAZO -> "Prazo acabando";
            case ENCERRADA -> switch (campo) {
                case "publicacao" -> "Saiu da publicação diária";
                default -> e.getValorNovo() != null && e.getValorNovo().startsWith("Não está")
                        ? "Anúncio retirado" : "Venda encerrada";
            };
            case PRECO -> "Preço mudou";
            case MODALIDADE -> normalizar(e.getValorNovo()).contains("venda direta")
                    ? "Entrou em Venda Direta" : "Mudou a modalidade de venda";
            case PAGAMENTO -> "Mudou o financiamento";
            case DESPESAS -> "Mudaram as regras de IPTU e condomínio";
            case OUTRO -> switch (campo) {
                case "valorAvaliacao" -> "Mudou o valor de avaliação";
                case "endereco" -> "Mudou o endereço";
                default -> "Outra mudança no anúncio";
            };
        };
    }

    private static String normalizar(String texto) {
        return texto == null ? "" : Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }
}
