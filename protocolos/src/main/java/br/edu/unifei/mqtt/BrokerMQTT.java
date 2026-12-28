package br.edu.unifei.mqtt;

import br.edu.unifei.utils.LogUtils;
import br.edu.unifei.utils.YamlUtils;
import com.hivemq.embedded.EmbeddedHiveMQ;
import com.hivemq.embedded.EmbeddedHiveMQBuilder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Classe responsável por inicializar e gerenciar um broker MQTT embarcado usando HiveMQ CE.
 * <p>
 *     O {@code BrokerMQTT} lê as configurações de um arquivo YAML chamado {@code config.yml}, localizado
 *     preferencialmente na raiz do projeto (externo) ou no classpath (interno). As configurações são mapeadas para
 *     gerar dinamicamente o {@code config.xml} necessário para iniciar o HiveMQ.
 * </p>
 * <p>
 *     O YAML suporta todas as opções de configuração do HiveMQ utilizados pelo barramento, como listener, fila de
 *     mensagens, QoS, persistência, restrições de conexão e tópicos compartilhados.
 * </p>
 */
public class BrokerMQTT {

    /** Instância de HiveMQ embarcado. **/
    private EmbeddedHiveMQ hiveMQ;

    /** Diretório temporário onde o {@code config.xml} é gerado a partir do YAML.**/
    private final Path hiveMQConfigDir;

    /**
     * Construtor que carrega o YAML, gera o {@code config.xml} e prepara o broker.
     * <p>
     *     Caso haja falha ao carregar o YAML ou gerar o XML, uma {@link RuntimeException} é lançada.
     * </p>
     */
    public BrokerMQTT() {
        try {
            Map<String, Object> config = YamlUtils.loadYamlConfig();
            this.hiveMQConfigDir = gerarHiveMQConfig(config);
        } catch (Exception ex) {
            LogUtils.logError("Erro ao configurar o broker MQTT: %s", ex.getMessage());
            throw new RuntimeException("Falha ao configurar o broker MQTT", ex);
        }
    }

    /**
     * Gera dinamicamente o arquivo {@code config.xml} do HiveMQ a partir das configurações do YAML.
     *
     * @param config Mapa de configurações carregado do YAML.
     * @return Path do diretório temporário contendo o {@code config.xml}.
     */
    private Path gerarHiveMQConfig(Map<String, Object> config) {
        try {
            Integer port = YamlUtils.getInt(config, "mqtt.port", 1883);
            String bind = YamlUtils.getString(config, "mqtt.bind", "127.0.0.1");

            Integer qmSize = YamlUtils.getInt(config, "mqtt.queued_message.max_queue_size", 10);
            String qmStrategy = YamlUtils.getString(config, "mqtt.queued_message.strategy", "discard");

            Boolean taEnabled = YamlUtils.getBoolean(config, "mqtt.topic_alias.enabled", true);
            Integer taMaxPerClient = YamlUtils.getInt(config, "mqtt.topic_alias.max_per_client", 2);

            Integer msgExp = YamlUtils.getInt(config, "mqtt.message_expiry.max_interval", 10);

            Integer sessExp = YamlUtils.getInt(config, "mqtt.session_expiry.max_interval", 10);

            Boolean kaUnlimited = YamlUtils.getBoolean(config, "mqtt.keep_alive.allow_unlimited", true);
            Integer kaMax = YamlUtils.getInt(config, "mqtt.keep_alive.max_keep_alive", 5);

            Integer packMaxSize = YamlUtils.getInt(config, "mqtt.packets.max_packet_size", 1048576);

            Integer rcvMaxServer = YamlUtils.getInt(config, "mqtt.receive_maximum.server_receive_maximum", 5);

            Integer qosMax = YamlUtils.getInt(config, "mqtt.qos.max_qos", 2);

            Boolean wildcard = YamlUtils.getBoolean(config, "mqtt.wildcard_subscriptions.enabled", true);

            Boolean shared = YamlUtils.getBoolean(config, "mqtt.shared_subscriptions.enabled", true);

            Boolean identifier = YamlUtils.getBoolean(config, "mqtt.subscription_identifier.enabled", true);

            Integer restMaxConn = YamlUtils.getInt(config, "mqtt.restrictions.max_connections", 5);

            String persistence = YamlUtils.getString(config, "mqtt.persistence.mode", "in-memory")
                    .toLowerCase()
                    .replace("_", "-");

            String xml= """
                    <hivemq>
                      <listeners>
                        <tcp-listener>
                          <port>%d</port>
                          <bind-address>%s</bind-address>
                          <name>mqtt-listener</name>
                        </tcp-listener>
                      </listeners>
        
                      <mqtt>
                        <queued-messages>
                          <max-queue-size>%d</max-queue-size>
                          <strategy>%s</strategy>
                        </queued-messages>
        
                        <topic-alias>
                          <enabled>%s</enabled>
                          <max-per-client>%d</max-per-client>
                        </topic-alias>
        
                        <message-expiry>
                          <max-interval>%d</max-interval>
                        </message-expiry>
        
                        <session-expiry>
                          <max-interval>%d</max-interval>
                        </session-expiry>
        
                        <keep-alive>
                          <allow-unlimited>%s</allow-unlimited>
                          <max-keep-alive>%d</max-keep-alive>
                        </keep-alive>
        
                        <packets>
                          <max-packet-size>%d</max-packet-size>
                        </packets>
        
                        <receive-maximum>
                          <server-receive-maximum>%d</server-receive-maximum>
                        </receive-maximum>
        
                        <quality-of-service>
                          <max-qos>%d</max-qos>
                        </quality-of-service>
        
                        <wildcard-subscriptions>
                          <enabled>%s</enabled>
                        </wildcard-subscriptions>
        
                        <shared-subscriptions>
                          <enabled>%s</enabled>
                        </shared-subscriptions>
        
                        <subscription-identifier>
                          <enabled>%s</enabled>
                        </subscription-identifier>
                      </mqtt>
        
                      <restrictions>
                        <max-connections>%d</max-connections>
                      </restrictions>
        
                      <persistence>
                        <mode>%s</mode>
                      </persistence>
                    </hivemq>
                    """.formatted(port, bind, qmSize, qmStrategy, taEnabled, taMaxPerClient, msgExp, sessExp,
                                    kaUnlimited, kaMax, packMaxSize, rcvMaxServer, qosMax, wildcard, shared,
                                    identifier, restMaxConn, persistence);

            Path dir = Files.createTempDirectory("hivemq-config");
            Path file = dir.resolve("config.xml");
            Files.writeString(file, xml);
            return dir;

        } catch (Exception e) {
            throw new RuntimeException("Erro ao gerar config.xml", e);
        }
    }

    /**
     * Inicia o broker MQTT embarcado.
     * <p>
     *     Utiliza o {@code config.xml} gerado a partir do YAML. Caso o HiveMQ não consiga iniciar, os erros são logados.
     * </p>
     */
    public void iniciarBroker() {
        EmbeddedHiveMQBuilder builder = EmbeddedHiveMQ.builder().withConfigurationFolder(hiveMQConfigDir);

        hiveMQ = builder.build();
        try {
            hiveMQ.start().join();
            LogUtils.logInfo("Broker MQTT iniciado com sucesso.");
        } catch (final Exception ex) {
            LogUtils.logError("Erro ao iniciar o broker MQTT: %s", ex.getMessage());
        }
    }

    /**
     * Encerra o broker MQTT embarcado.
     * <p>
     *     Todos os recursos do HiveMQ são liberados e logs de encerramento são gerados.
     * </p>
     */
    public void pararBroker() {
        try {
            if (hiveMQ != null) {
                hiveMQ.stop().join();
            }

            if (hiveMQConfigDir != null) {
                try (Stream<Path> stream = Files.walk(hiveMQConfigDir)) {
                    stream.sorted(Comparator.reverseOrder()).forEach(p -> {
                        try { Files.deleteIfExists(p); }
                        catch (Exception ignored) {}
                    });
                }
            }

            LogUtils.logInfo("Broker MQTT encerrado com sucesso.");
        } catch (final Exception ex) {
            LogUtils.logError("Erro ao encerrar o broker MQTT: %s", ex.getMessage());
        }
    }
}
