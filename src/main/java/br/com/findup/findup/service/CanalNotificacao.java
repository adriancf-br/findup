package br.com.findup.findup.service;

import br.com.findup.findup.entity.Notificacao;

/**
 * Canal extra de entrega de uma notificação já gravada (o sino do app é a própria tabela).
 * Na v2, e-mail imediato, resumo diário e push entram como implementações desta interface,
 * sem mexer na detecção de mudanças.
 */
public interface CanalNotificacao {

    void entregar(Notificacao notificacao);
}
