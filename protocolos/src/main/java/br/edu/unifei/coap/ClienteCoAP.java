package br.edu.unifei.coap;

import br.edu.unifei.modelos.mensagem.Mensagem;
import br.edu.unifei.utils.LogUtils;
import br.edu.unifei.utils.YamlUtils;
import org.eclipse.californium.core.CoapClient;
import org.eclipse.californium.core.CoapResponse;
import org.eclipse.californium.core.coap.CoAP;
import org.eclipse.californium.core.coap.MediaTypeRegistry;
import org.eclipse.californium.core.coap.Request;
import org.eclipse.californium.core.config.CoapConfig;
import org.eclipse.californium.elements.config.Configuration;

import java.net.URI;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Classe responsável por gerenciar o cliente CoAP para o envio de mensagens.
 * <p>
 * O {@code ClienteCoAP} lê as configurações de um arquivo YAML e configura o cliente para enviar requisições POST
 * para endpoints CoAP.
 * </p>
 */
public class ClienteCoAP {

    /**
     * Configuração de rede do Californium para o cliente
     */
    private Configuration configuration;

    /**
     * Construtor que carrega o YAML e configura o cliente CoAP.
     */
    public ClienteCoAP() {
        try {
            Map<String, Object> config = YamlUtils.loadYamlConfig();
            configurarCliente(config);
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

        configuration.set(CoapConfig.PREFERRED_BLOCK_SIZE, blockSize);
        configuration.set(CoapConfig.MAX_MESSAGE_SIZE, maxIncomingBlock);
        configuration.set(CoapConfig.MAX_RESOURCE_BODY_SIZE, maxIncomingBlock);

        configuration.set(CoapConfig.ACK_TIMEOUT, 2000, TimeUnit.MILLISECONDS);
        configuration.set(CoapConfig.ACK_INIT_RANDOM, 1.5f);
        configuration.set(CoapConfig.MAX_RETRANSMIT, 4);

        LogUtils.logInfo("Cliente CoAP configurado com block_size=%d, max_incoming_block=%d",
                blockSize, maxIncomingBlock);
    }

    /**
     * Envia uma mensagem via protocolo CoAP.
     *
     * @param mensagem A {@link Mensagem} a ser enviada.
     */
    public void enviarMensagem(Mensagem mensagem) {
        CoapClient client = null;

        try {
            String destino = mensagem.getDestino();

            if (!destino.startsWith("coap://")) {
                destino = "coap://" + destino;
            }

            URI uri = new URI(destino);
            client = new CoapClient(uri);
            client.setEndpoint(null);

            if (configuration != null) {
                client.setTimeout(configuration.get(CoapConfig.ACK_TIMEOUT, TimeUnit.MILLISECONDS));
            }

            String mensagemJson = mensagem.toJson();

            LogUtils.logDebug("Enviando mensagem CoAP para %s: %s", destino, mensagemJson);

            Request request = Request.newPost();
            request.setPayload(mensagemJson);
            request.getOptions().setContentFormat(MediaTypeRegistry.APPLICATION_JSON);

            CoapResponse response = client.advanced(request);

            if (response != null) {
                CoAP.ResponseCode code = response.getCode();
                String responsePayload = response.getResponseText();

                if (code.isSuccess()) {
                    LogUtils.logInfo("Mensagem CoAP enviada com sucesso. Código: %s, Resposta: %s",
                            code, responsePayload);
                } else {
                    LogUtils.logWarn("Resposta CoAP com código de erro: %s, Payload: %s",
                            code, responsePayload);
                }
            } else {
                LogUtils.logWarn("Nenhuma resposta recebida do servidor CoAP para %s", destino);
            }

        } catch (Exception e) {
            LogUtils.logError("Erro ao enviar mensagem CoAP: %s", e.getMessage());
        } finally {
            if (client != null) {
                client.shutdown();
            }
        }
    }
}
