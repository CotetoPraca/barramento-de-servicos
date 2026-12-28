package br.edu.unifei.coap;

import br.edu.unifei.modelos.mensagem.Mensagem;
import br.edu.unifei.modelos.protocolo.Protocolo;
import br.edu.unifei.utils.LogUtils;

/**
 * Classe responsável por configurar e gerenciar a comunicação CoAP, permitindo ao barramento o envio e recebimento de
 * mensagens através deste protocolo usando Eclipse Californium.
 * <p>
 * O {@code ProtocoloCoAP} orquestra o {@link ClienteCoAP} (para enviar mensagens) e o {@link ServidorCoAP} (para
 * receber mensagens).
 * </p>
 */
public class ProtocoloCoAP extends Protocolo {

    /**
     * Client CoAP responsável por enviar mensagens.
     */
    private final ClienteCoAP clienteCoAP;
    /**
     * Servidor CoAP responsável por receber mensagens.
     */
    private final ServidorCoAP servidorCoAP;

    /**
     * Construtor que inicializa o cliente e o servidor CoAP.
     * <p>
     * Ambos são configurador a partir do arquivo YAML {@code config.yml}.
     * </p>
     */
    public ProtocoloCoAP() {
        try {
            this.clienteCoAP = new ClienteCoAP();
            this.servidorCoAP = new ServidorCoAP(this);

            LogUtils.logInfo("Protocolo CoAP inicializado com sucesso.");
        } catch (Exception e) {
            LogUtils.logError("Erro ao inicializar o protocolo CoAP: %s", e.getMessage());
            throw new RuntimeException("Falha ao inicializar ProtocoloCoAP", e);
        }
    }

    /**
     * Envia uma mensagem via protocolo CoAP usando o {@link ClienteCoAP}.
     *
     * @param mensagem A {@link Mensagem} a ser enviada.
     */
    @Override
    public void enviarMensagem(Mensagem mensagem) {
        if (clienteCoAP != null) {
            clienteCoAP.enviarMensagem(mensagem);
        } else {
            LogUtils.logError("cliente CoAP não inicializado. Não foi possível enviar a mensagem.");
        }
    }

    /**
     * Desconecta o cliente e o servidor CoAP, liberando os recursos utilizados.
     */
    @Override
    public void desconectar() {
        try {
            if (clienteCoAP != null) {
                clienteCoAP.shutdown();
            }
            if (servidorCoAP != null) {
                servidorCoAP.parar();
            }
            LogUtils.logInfo("Protocolo CoAP desconectado.");
        } catch (Exception e) {
            LogUtils.logError("Erro ao desativar o protocolo CoAP: %s", e.getMessage());
        }
    }
}
