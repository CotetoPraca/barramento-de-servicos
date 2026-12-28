package br.edu.unifei.barramento;

import br.edu.unifei.modelos.mensagem.Mensagem;
import br.edu.unifei.utils.LogUtils;

import java.util.LinkedList;
import java.util.Queue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Classe responsável por armazenar e gerenciar uma fila de mensagens para processamento. A fila utiliza um mecanismo
 * de espera ativa para sincronizar a adição e remoção de mensagens.
 */
public class FilaDeMensagens {

    /**
     * Fila de mensagens a serem processadas pelo barramento. Ela armazena objetos {@link Mensagem} e é utilizado
     * para organizar o fluxo de mensagens recebidas antes de seu processamento.
     */
    private final BlockingQueue<Mensagem> fila = new LinkedBlockingQueue<>();
    private final AtomicInteger peakSize = new AtomicInteger(0);

    /**
     * Adiciona uma nova mensagem à fila de forma sincronizada e notifica todas as threads em espera.
     *
     * @param mensagem A {@link Mensagem} a ser adicionada à fila.
     */
    public void adicionar(Mensagem mensagem) {
        try {
            fila.put(mensagem);
            int size = fila.size();
            peakSize.updateAndGet(current -> Math.max(current, size));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LogUtils.logError("Interrupção ao adicionar mensagem na fila: %s", e.getMessage());
        }
    }

    /**
     * Remove e retorna a primeira mensagem da fila de forma sincronizada. Caso a fila esteja vazia, a thread entra em
     * modo de espera até que uma nova mensagem seja adicionada.
     *
     * @return A {@link Mensagem} removida da fila.
     */
    public Mensagem remover() {
        try {
            return fila.poll(100, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    public int getSize() {
        return fila.size();
    }

    public int getPeakSize() {
        return peakSize.get();
    }
}
