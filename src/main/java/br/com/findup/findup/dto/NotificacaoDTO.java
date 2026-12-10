package br.com.findup.findup.dto;

/** Notificação do sino: o evento e a identificação do imóvel. */
public record NotificacaoDTO(
        Long id,
        boolean lida,
        String criadaEm,
        String numeroImovel,
        String bairro,
        String cidade,
        String uf,
        EventoImovelDTO evento
) {}
