package br.edu.unifei.coap;

import br.edu.unifei.barramento.Barramento;
import br.edu.unifei.barramento.ControladorDoBarramento;
import br.edu.unifei.barramento.workers.WorkerDeProcessamento;
import br.edu.unifei.barramento.workers.WorkerDeRecepcao;
import br.edu.unifei.utils.YamlUtils;

import java.util.Map;

/**
 * Controlador responsável por gerenciar a comunicação do protocolo CoAP, inicializando os workers responsáveis por
 * receber e processar mensagens. Lida também com a desconexão apropriada dos recursos CoAP quando a aplicação é
 * encerrada.
 */
public class ControladorDoProtocoloCoAP extends ControladorDoBarramento {

    private final ProtocoloCoAP protocoloCoAP;

    /**
     * Construtor que inicializa o controlador CoAP e configura o protocolo CoAP.
     *
     */
    public ControladorDoProtocoloCoAP(Barramento barramento) {
        super(barramento);
        this.protocoloCoAP = new ProtocoloCoAP();
        this.protocoloCoAP.setControlador(this);
    }

    /**
     * Inicializa os wokers responsáveis pelo recebimento ({@link WorkerDeRecepcao}) e processamento
     * ({@link WorkerDeProcessamento}) de mensagens CoAP.
     * Cada worker é executado em uma thread separada.
     */
    @Override
    protected void iniciarWorkers() {
        Map<String, Object> config = YamlUtils.loadYamlConfig();
        int nWorkers = YamlUtils.getInt(config, "coap.workers", 4);

        for (int i = 0; i < nWorkers; i++) {
            WorkerDeProcessamento worker = new WorkerDeProcessamento(
                    protocoloCoAP, barramento, filaDeMensagens
            );
            workersDeProcessamento.add(worker);
            Thread t = new Thread(worker, "coap_worker-" + i);
            t.setDaemon(true);
            t.start();
        }

        workerDeRecepcao = new WorkerDeRecepcao(filaDeMensagens);
        new Thread(workerDeRecepcao, "coap-reception-worker").start();
    }

    /**
     * Encerra os workers e desconecta o protocolo CoAP de forma segura.
     * Esta operação é realizada durante o desligamento da aplicação.
     */
    @Override
    protected void pararWorkers() {
        protocoloCoAP.desconectar();
        workerDeRecepcao.parar();
        workersDeProcessamento.forEach(WorkerDeProcessamento::parar);
    }
}
