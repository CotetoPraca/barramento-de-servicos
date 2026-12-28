package br.edu.unifei.mqtt;

import br.edu.unifei.barramento.Barramento;
import br.edu.unifei.barramento.ControladorDoBarramento;
import br.edu.unifei.barramento.workers.WorkerDeProcessamento;
import br.edu.unifei.barramento.workers.WorkerDeRecepcao;
import br.edu.unifei.utils.YamlUtils;

import java.util.Map;

/**
 * Classe responsável por gerenciar a comunicação utilizando o protocolo MQTT, inicializando os workers responsáveis
 * por receber e processar mensagens. Lida também com a desconexão apropriada dos recursos MQTT quando a aplicação é
 * encerrada.
 */
public class ControladorDoProtocoloMQTT extends ControladorDoBarramento {

    private final ProtocoloMQTT protocoloMQTT;

    /**
     * Construtor que inicializa o controlador MQTT e configura o protocolo MQTT.
     */
    public ControladorDoProtocoloMQTT(Barramento barramento) {
        super(barramento);
        this.protocoloMQTT = new ProtocoloMQTT();
        this.protocoloMQTT.setControlador(this);
    }

    /**
     * Inicializa os workers responsáveis pelo recebimento ({@link WorkerDeRecepcao}) e processamento
     * ({@link WorkerDeProcessamento}) de mensagens MQTT.
     * Cada worker é executado em uma thread separada.
     */
    @Override
    protected void iniciarWorkers() {
        Map<String, Object> config = YamlUtils.loadYamlConfig();
        int nWorkers = YamlUtils.getInt(config, "mqtt.workers", 4);

        for (int i = 0; i < nWorkers; i++) {
            WorkerDeProcessamento worker = new WorkerDeProcessamento(
                    protocoloMQTT, barramento, filaDeMensagens
            );
            workersDeProcessamento.add(worker);
            Thread t = new Thread(worker, "mqtt_worker-" + i);
            t.setDaemon(true);
            t.start();
        }

        workerDeRecepcao = new WorkerDeRecepcao(filaDeMensagens);
        new Thread(workerDeRecepcao, "mqtt-reception-worker").start();
    }

    /**
     * Encerra os workers e desconecta o protocolo MQTT de forma segura.
     * Esta operação é realizada durante o desligamento da aplicação.
     */
    @Override
    protected void pararWorkers() {
        protocoloMQTT.desconectar();
        workerDeRecepcao.parar();
        workersDeProcessamento.forEach(WorkerDeProcessamento::parar);
    }
}
