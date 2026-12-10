package br.com.findup.findup.entity;

/** Tipos de mudança monitorados, cada um com a sua prioridade. */
public enum TipoEvento {
    DISPUTA(Prioridade.URGENTE),
    PRAZO(Prioridade.URGENTE),
    ENCERRADA(Prioridade.URGENTE),
    PRECO(Prioridade.IMPORTANTE),
    MODALIDADE(Prioridade.IMPORTANTE),
    PAGAMENTO(Prioridade.IMPORTANTE),
    DESPESAS(Prioridade.IMPORTANTE),
    OUTRO(Prioridade.INFORMATIVO);

    private final Prioridade prioridade;

    TipoEvento(Prioridade prioridade) {
        this.prioridade = prioridade;
    }

    public Prioridade prioridade() {
        return prioridade;
    }
}
