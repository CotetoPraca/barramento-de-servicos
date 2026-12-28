package br.edu.unifei.barramento.workers;

import br.edu.unifei.barramento.FilaDeMensagens;
import br.edu.unifei.modelos.mensagem.Mensagem;
import br.edu.unifei.utils.LogUtils;
import com.google.gson.JsonPrimitive;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Worker responsável por receber mensagens e adicioná-las à fila para processamento posterior. Cada implementação
 * de {@link br.edu.unifei.modelos.protocolo.Protocolo} pode ter uma variação específica desse worker.
 *
 * <p>
 *     Este worker funciona de forma independente, permitindo que a recepção de mensagens ocorra paralelamente ao
 *     processamento, sem interferência entre as operações.
 * </p>
 */
public class WorkerDeRecepcao implements Runnable {

    /**
     * A {@link FilaDeMensagens} que armazena as mensagens recebidas para serem processadas.
     */
    private final FilaDeMensagens fila;

    private static final AtomicInteger receivedCount = new AtomicInteger(0);

    /**
     * Latch usado para bloquear a thread até que o worker seja parado.
     */
    private final CountDownLatch latch;

    /**
     * Construtor do WorkerDeRecepcao.
     *
     * @param fila A {@link FilaDeMensagens} onde as mensagens recebidas serão armazenadas.
     */
    public WorkerDeRecepcao(FilaDeMensagens fila) {
        this.fila = fila;
        this.latch = new CountDownLatch(1);
    }

    /**
     * Adiciona a mensagem recebida à fila de mensagens para processamento.
     *
     * @param mensagem A mensagem recebida a ser adicionada à {@link FilaDeMensagens}.
     */
    public void adicionarMensagemAFila(Mensagem mensagem) {
        int rcvCount = receivedCount.incrementAndGet();
        mensagem.adicionarAoMetadata("s3b_last_received_count", new JsonPrimitive(rcvCount));
        LogUtils.logDebug("Total atual de mensagens recebidas: %d", rcvCount);
        fila.adicionar(mensagem);
        LogUtils.logInfo("Mensagem recebida e adicionada à fila.");
    }

    /**
     * Executa o worker. A thread fica bloqueada aguardando o {@code parar()} ser chamado, liberando
     * recursos de CPU enquanto aguarda.
     */
    @Override
    public void run() {
        try {
            LogUtils.logInfo("Worker de Recepção inciando e aguardando...");
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LogUtils.logWarn("Worker de Recepção interrompido por exceção: %s", e.getMessage());
        }
        LogUtils.logInfo("Worker de Recepção encerrado.");
    }

    /**
     * Para o worker liberando a thread bloqueada no latch.
     */
    public void parar() {
        latch.countDown();
        LogUtils.logInfo("Sinal de parada enviado ao Worker de Recepção.");
    }
}
