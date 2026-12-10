package br.com.findup.findup.entity;

/** Nível do "sino" de um imóvel com estrela: o que gera notificação para o usuário. */
public enum NivelAlerta {
    /** Urgentes e também preço, modalidade, pagamento, despesas e outras mudanças. */
    TODAS,
    /** Só lance/disputa, prazo acabando, venda encerrada ou anúncio retirado (padrão). */
    URGENTES,
    /** Nada: o imóvel só fica guardado. */
    NENHUM;

    public boolean permite(Prioridade prioridade) {
        return switch (this) {
            case TODAS -> true;
            case URGENTES -> prioridade == Prioridade.URGENTE;
            case NENHUM -> false;
        };
    }
}
