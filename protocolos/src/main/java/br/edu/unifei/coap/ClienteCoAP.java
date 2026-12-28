package br.edu.unifei.coap;

import br.edu.unifei.modelos.mensagem.Mensagem;
import br.edu.unifei.utils.LogUtils;
import br.edu.unifei.utils.YamlUtils;
import com.google.gson.JsonPrimitive;
import org.eclipse.californium.core.CoapClient;
import org.eclipse.californium.core.CoapHandler;
import org.eclipse.californium.core.CoapResponse;
import org.eclipse.californium.core.coap.CoAP;
import org.eclipse.californium.core.coap.MediaTypeRegistry;
import org.eclipse.californium.core.coap.Request;
import org.eclipse.californium.core.config.CoapConfig;
import org.eclipse.californium.core.network.CoapEndpoint;
import org.eclipse.californium.elements.config.Configuration;

import java.net.URI;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;

/**
 * Classe responsável por gerenciar o cliente CoAP para o envio de mensagens.
 * <p>
 * O {@code ClienteCoAP} lê as configurações de um arquivo YAML e configura o cliente para enviar requisições POST
 * para endpoints CoAP.
 * </p>
 */
public class ClienteCoAP {

    private final BlockingQueue<Mensagem> sendQueue = new LinkedBlockingDeque<>(50000);
    private final Thread senderThread;
    private Configuration configuration;

    /**
     * Construtor que carrega o YAML e configura o cliente CoAP.
     */
    public ClienteCoAP() {
        this.senderThread = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    Mensagem mensagem = sendQueue.take();
                    enviarInterno(mensagem);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }, "coap-s3b-sender");
        this.senderThread.setDaemon(true);

        try {
            Map<String, Object> config = YamlUtils.loadYamlConfig();
            configurarCliente(config);
            this.senderThread.start();
        } catch (Exception ex) {
            LogUtils.logError("Erro ao configurar o cliente CoAP: %s", ex.getMessage());
            throw new RuntimeException("Falha ao configurar o cliente CoAP", ex);
        }
    }

    /**
     * Configura o cliente CoAP a partir das configurações do YAML.
     *
     * @param config Mapa de configurações carregado do YAML.
     */
    private void configurarCliente(Map<String, Object> config) {
        Integer blockSize = YamlUtils.getInt(config, "coap.client.block_size", 1024);
        Integer maxIncomingBlock = YamlUtils.getInt(config, "coap.client.max_incoming_block", 16384);

        this.configuration = Configuration.createStandardWithoutFile();
        this.configuration.set(CoapConfig.PREFERRED_BLOCK_SIZE, blockSize);
        this.configuration.set(CoapConfig.MAX_MESSAGE_SIZE, maxIncomingBlock);
        this.configuration.set(CoapConfig.MAX_RESOURCE_BODY_SIZE, maxIncomingBlock);
        this.configuration.set(CoapConfig.ACK_TIMEOUT, 2000, TimeUnit.MILLISECONDS);
        this.configuration.set(CoapConfig.ACK_INIT_RANDOM, 1.5f);
        this.configuration.set(CoapConfig.MAX_RETRANSMIT, 4);
        this.configuration.set(CoapConfig.NSTART, 1000);
        this.configuration.set(CoapConfig.MAX_ACTIVE_PEERS, 100);

        LogUtils.logInfo("Cliente CoAP configurado com block_size=%d, max_incoming_block=%d",
                blockSize, maxIncomingBlock);
    }

    /**
     * Envia uma mensagem via protocolo CoAP.
     *
     * @param mensagem A {@link Mensagem} a ser enviada.
     */
    public void enviarMensagem(Mensagem mensagem) {
        try {
            sendQueue.put(mensagem);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LogUtils.logError("Interrupção ao enfileirar mensagem CoAP: %s", e.getMessage());
        }
    }


    public void enviarInterno(Mensagem mensagem) {
        String destino = mensagem.getDestino();
        String uri = destino.startsWith("coap://") ? destino : "coap://" + destino;

        try {
            CoapClient client = new CoapClient(new URI(uri));
            client.setTimeout(configuration.get(CoapConfig.ACK_TIMEOUT, TimeUnit.MILLISECONDS));

            try {
                String mensagemJson = mensagem.toJson();
                Request request = Request.newPost();
                request.setPayload(mensagemJson);
                request.getOptions().setContentFormat(MediaTypeRegistry.APPLICATION_JSON);

                CoapResponse response = client.advanced(request);

                if (response != null && response.getCode().isSuccess()) {
                    LogUtils.logInfo("Mensagem CoAP enviada com sucesso para %s", uri);
                } else if (response != null) {
                    LogUtils.logWarn("Resposta CoAP com erro: %s", response.getCode());
                } else {
                    LogUtils.logError("Sem resposta CoAP para %s", uri);
                }
            } finally {
                client.shutdown();
            }

        } catch (Exception e) {
            LogUtils.logError("Erro ao enviar mensagem CoAP para %s: %s", destino, e.getMessage());
        }
    }

    public void shutdown() {
        senderThread.interrupt();
    }
}
