package br.edu.unifei.coap;

import br.edu.unifei.modelos.mensagem.Mensagem;
import br.edu.unifei.utils.LogUtils;
import br.edu.unifei.utils.YamlUtils;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import org.eclipse.californium.core.CoapExchange;
import org.eclipse.californium.core.CoapResource;
import org.eclipse.californium.core.CoapServer;
import org.eclipse.californium.core.coap.CoAP;
import org.eclipse.californium.core.config.CoapConfig;
import org.eclipse.californium.core.network.CoapEndpoint;
import org.eclipse.californium.elements.config.Configuration;

import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class ServidorCoAP {
    /**
     * Referência ao protocolo CoAP para callback.
     */
    private final ProtocoloCoAP protocoloCoAP;
    /**
     * Instância do servidor CoAP.
     */
    private CoapServer server;
    /**
     * Configurações de rede do Californium.
     */
    private Configuration configuration;
    /**
     * Host do servidor.
     */
    private String host;
    /**
     * Porta do servidor.
     */
    private int port;

    /**
     * Construtor que carrega o YAML e configura o servidor CoAP.
     *
     * @param protocoloCoAP Instância do {@link ProtocoloCoAP} para callback.
     */
    public ServidorCoAP(ProtocoloCoAP protocoloCoAP) {
        this.protocoloCoAP = protocoloCoAP;
        try {
            Map<String, Object> config = YamlUtils.loadYamlConfig();
            configurarServidor(config);
            iniciarServidor();
        } catch (Exception ex) {
            LogUtils.logError("Erro ao configurar o servidor CoAP: %s", ex.getMessage());
            throw new RuntimeException("Falha ao configurar o servidor CoAP", ex);
        }
    }

    /**
     * Configura o servidor CoAP a partir das configurações do YAML.
     *
     * @param config Mapa de configurações carregado do YAML.
     */
    private void configurarServidor(Map<String, Object> config) {
        this.host = YamlUtils.getString(config, "coap.host", "localhost");
        this.port = YamlUtils.getInt(config, "coap.port", 5683);

        Integer blockSize = YamlUtils.getInt(config, "coap.block_size", 1024);
        Integer maxIncomingBlock = YamlUtils.getInt(config, "coap.max_incoming_block", 16384);

        this.configuration = Configuration.createStandardWithoutFile();

        configuration.set(CoapConfig.PREFERRED_BLOCK_SIZE, blockSize);
        configuration.set(CoapConfig.MAX_MESSAGE_SIZE, maxIncomingBlock);
        configuration.set(CoapConfig.MAX_RESOURCE_BODY_SIZE, maxIncomingBlock);

        configuration.set(CoapConfig.ACK_TIMEOUT, 2000, TimeUnit.MILLISECONDS);
        configuration.set(CoapConfig.ACK_INIT_RANDOM, 1.5f);
        configuration.set(CoapConfig.MAX_RETRANSMIT, 4);

        LogUtils.logInfo("Servidor CoAP configurado: %s:%d", host, port);
    }

    /**
     * Inicia o servidor CoAP e registra o recurso /coap/barramento.
     */
    private void iniciarServidor() {
        try {
            server = new CoapServer(configuration);

            InetSocketAddress bindAddress = new InetSocketAddress(host, port);
            CoapEndpoint.Builder builder = new CoapEndpoint.Builder();
            builder.setInetSocketAddress(bindAddress);
            builder.setConfiguration(configuration);

            server.addEndpoint(builder.build());

            server.add(new RecursoCoAP());

            server.start();

            LogUtils.logInfo("Servidor CoAP iniciado com sucesso em %s:%d", host, port);
        } catch (Exception ex) {
            LogUtils.logError("Erro ao iniciar o servidor CoAP: %s", ex.getMessage());
            throw new RuntimeException("Falha ao iniciar o servidor CoAP", ex);
        }
    }

    /**
     * Encerra o servidor CoAP.
     */
    public void parar() {
        try {
            if (server != null) {
                server.stop();
                server.destroy();
                LogUtils.logInfo("Servidor CoAP encerrado com sucesso.");
            }
        } catch (Exception ex) {
            LogUtils.logError("Erro ao encerrar o servidor CoAP: %s", ex.getMessage());
        }
    }

    /**
     * Classe interna que representa o recurso CoAP /coap/barramento
     */
    private class RecursoCoAP extends CoapResource {

        public RecursoCoAP() {
            super("coap");
            add(new RecursoBarramento());
            getAttributes().setTitle("Recurso CoAP do Barramento");
        }

        /**
         * Classe interna que representa o recurso /coap/barramento.
         */
        private class RecursoBarramento extends CoapResource {

            public RecursoBarramento() {
                super("barramento");
                getAttributes().setTitle("Endpoint do Barramento");
            }

            @Override
            public void handlePOST(CoapExchange exchange) {
                try {
                    String payload = exchange.getRequestText();

                    LogUtils.logInfo("Mensagem recebida via CoAP: %s", payload);

                    Mensagem mensagemRecebida = Mensagem.fromJson(payload);

                    String acao = mensagemRecebida.getAcao();
                    String destino = mensagemRecebida.getDestino();

                    String sufixo_timestamp = "";
                    if (mensagemRecebida.getOrigem().contains("cliente")) {
                        sufixo_timestamp += "_cliente";
                    } else if (mensagemRecebida.getOrigem().contains("servidor")) {
                        sufixo_timestamp += "_servidor";
                    } else if (mensagemRecebida.getOrigem().contains("embarcado")) {
                        sufixo_timestamp += "_embarcado";
                    }
                    mensagemRecebida.adicionarAoMetadata(
                            String.format("timestamp_bus_msg_recebida%s", sufixo_timestamp),
                            new JsonPrimitive(System.currentTimeMillis()));

                    if (acao.equals("ENVIAR_MENSAGEM") && destino.isEmpty()) {
                        Mensagem mensagemErro = getMensagemErro(mensagemRecebida);
                        protocoloCoAP.enviarMensagem(mensagemErro);

                        exchange.respond(CoAP.ResponseCode.BAD_REQUEST, "Destino não informado");
                        return;
                    }

                    ControladorDoProtocoloCoAP controlador = (ControladorDoProtocoloCoAP) protocoloCoAP.getControlador();
                    controlador.adicionarMensagemAFila(mensagemRecebida);

                    exchange.respond(CoAP.ResponseCode.CHANGED);

                } catch (Exception e) {
                    LogUtils.logError("Erro ao processar mensagem recebida: %s", e.getMessage());
                    exchange.respond(CoAP.ResponseCode.INTERNAL_SERVER_ERROR, "Erro ao processar mensagem");
                }
            }

            /**
             * Gera uma mensagem de erro informado a falta de um destino na mensagem recebida.
             *
             * @param mensagemRecebida Mensagem recebida que gerou o erro.
             * @return Uma instância de {@link Mensagem} com as informações do erro.
             */
            private Mensagem getMensagemErro(Mensagem mensagemRecebida) {
                JsonObject conteudoErro = new JsonObject();
                conteudoErro.addProperty("resultado", "Erro no envio: Destino não informado");

                return new Mensagem(
                        "ERRO_ENVIO",
                        "barramento",
                        mensagemRecebida.getOrigem(),
                        conteudoErro
                );
            }
        }
    }
}
