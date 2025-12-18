package br.edu.unifei.coap;

import br.edu.unifei.modelos.mensagem.Mensagem;
import br.edu.unifei.utils.LogUtils;
import com.google.gson.JsonObject;
import org.eclipse.californium.core.CoapExchange;
import org.eclipse.californium.core.CoapResource;
import org.eclipse.californium.core.CoapServer;
import org.eclipse.californium.core.coap.CoAP;
import org.eclipse.californium.elements.config.Configuration;
import org.junit.jupiter.api.*;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class ClienteCoAPTest {

    private static CoapServer servidorMock;
    private static final int PORTA_TESTE = 5685;
    private static final String HOST_TESTE = "localhost";
    private ClienteCoAP clienteCoAP;

    private static CountDownLatch latch;
    private static AtomicReference<String> payloadRecebido;

    @BeforeAll
    static void setupServidor() {
        Configuration configuration = Configuration.createStandardWithoutFile();
        servidorMock = new CoapServer(configuration, PORTA_TESTE);

        servidorMock.add(new CoapResource("coap") {
            {
                add(new CoapResource("barramento") {
                    @Override
                    public void handlePOST(CoapExchange exchange) {
                        payloadRecebido.set(exchange.getRequestText());
                        exchange.respond(CoAP.ResponseCode.CHANGED, "Mensagem recebida com sucesso");
                        latch.countDown();
                    }
                });
            }
        });

        servidorMock.start();
        LogUtils.logInfo("Servidor mock CoAP iniciado na porta %d", PORTA_TESTE);
    }

    @AfterAll
    static void tearDownServidor() {
        if (servidorMock != null) {
            servidorMock.stop();
            servidorMock.destroy();
            LogUtils.logInfo("Servidor mock CoAP encerrado");
        }
    }

    @BeforeEach
    void setUp() {
        clienteCoAP = new ClienteCoAP();
        latch = new CountDownLatch(1);
        payloadRecebido = new AtomicReference<>();
    }

    @Test
    @Order(1)
    @DisplayName("Deve enviar mensagem CoAP com sucesso")
    void deveEnviarMensagemComSucesso() throws InterruptedException {
        JsonObject conteudo = new JsonObject();
        conteudo.addProperty("campo", "valor");

        Mensagem mensagem = new Mensagem(
                "TESTE",
                "origem_teste",
                String.format("%s:%d/coap/barramento", HOST_TESTE, PORTA_TESTE),
                conteudo
        );

        clienteCoAP.enviarMensagem(mensagem);

        boolean recebido = latch.await(5, TimeUnit.SECONDS);
        assertTrue(recebido, "Mensagem deveria ter sido recebida pelo servidor");

        String payload = payloadRecebido.get();
        assertNotNull(payload, "Payload não deveria ser nulo");
        assertTrue(payload.contains("TESTE"), "Payload deveria conter a ação TESTE");
        assertTrue(payload.contains("origem_teste"), "Payload deveria conter a origem");
    }

    @Test
    @Order(2)
    @DisplayName("Deve adiconar o prefixo coap:// automaticamente")
    void deveAdicionarPrefixoCoAPAutomaticamente() throws InterruptedException {
        JsonObject conteudo = new JsonObject();
        conteudo.addProperty("campo", "valor");

        Mensagem mensagem = new Mensagem(
                "TESTE",
                "origem_teste",
                String.format("%s:%d/coap/barramento", HOST_TESTE, PORTA_TESTE),
                conteudo
        );

        clienteCoAP.enviarMensagem(mensagem);

        boolean recebido = latch.await(5, TimeUnit.SECONDS);
        assertTrue(recebido, "Mensagem deveria ter sido recebida mesmo sem o prefixo coap://");

        String payload = payloadRecebido.get();
        assertNotNull(payload, "Payload não deveria ser nulo");
        assertTrue(payload.contains("TESTE"), "Payload deveria conter a ação TESTE");
    }

    @Test
    @Order(3)
    @DisplayName("Deve converter mensagens para JSON corretamente")
    void deveConverterMensagensParaJSON() throws InterruptedException {
        JsonObject conteudo = new JsonObject();
        conteudo.addProperty("campo_string", "teste");
        conteudo.addProperty("campo_inteiro", 123);

        Mensagem mensagem = new Mensagem(
                "TESTE",
                "origem_teste",
                String.format("%s:%d/coap/barramento", HOST_TESTE, PORTA_TESTE),
                conteudo
        );

        clienteCoAP.enviarMensagem(mensagem);

        boolean recebido = latch.await(5, TimeUnit.SECONDS);
        assertTrue(recebido, "Mensagem deveria ter sido recebida pelo servidor");

        String payload = payloadRecebido.get();
        assertNotNull(payload, "Payload não deveria ser nulo");
        assertTrue(payload.contains("\"acao\":\"TESTE\""),
                "Payload deveria conter o campo ação com valor TESTE");
        assertTrue(payload.contains("\"origem\":\"origem_teste\""),
                "Payload deveria conter o campo origem com o valor origem_teste");
        assertTrue(payload.contains("\"campo_string\":\"teste\""),
                "Payload deveria conter o campo campo_string com o valor teste");
        assertTrue(payload.contains("\"campo_inteiro\":123"),
                "Payload deveria conter o campo campo_inteiro com o valor 123");
    }

    @Test
    @Order(4)
    @DisplayName("Deve tratar erro de destino inválido corretamente")
    void deveTratarErroDeDestinoInvalido() {
        JsonObject conteudo = new JsonObject();
        conteudo.addProperty("campo", "valor");

        Mensagem mensagem = new Mensagem(
                "TESTE",
                "origem_teste",
                "destino_invalido_sem_porta",
                conteudo
        );

        assertDoesNotThrow(() -> clienteCoAP.enviarMensagem(mensagem));
    }

    @Test
    @Order(5)
    @DisplayName("Deve tratar timeout do servidor")
    void deveTratarTimeoutDoServidor() {
        JsonObject conteudo = new JsonObject();
        conteudo.addProperty("campo", "valor");

        Mensagem mensagem = new Mensagem(
                "TESTE",
                "origem_teste",
                String.format("%s:9999/coap/barramento", HOST_TESTE),
                conteudo
        );

        assertDoesNotThrow(() -> clienteCoAP.enviarMensagem(mensagem));
    }

    @Test
    @Order(6)
    @DisplayName("Deve enviar múltiplas mensagens sequencialmente")
    void deveEnviarMultiplasMensagensSequencialmente() throws InterruptedException {
        int numMensagens = 3;
        CountDownLatch latchMultiplo = new CountDownLatch(numMensagens);

        servidorMock.getRoot().delete(new CoapResource("coap"));
        servidorMock.add(new CoapResource("coap") {
            {
                add(new CoapResource("barramento") {
                    @Override
                    public void handlePOST(CoapExchange exchange) {
                        exchange.respond(CoAP.ResponseCode.CHANGED);
                        latchMultiplo.countDown();
                    }
                });
            }
        });

        for (int i = 0; i < numMensagens; i++) {
            JsonObject conteudo = new JsonObject();
            conteudo.addProperty("mensagem", i);

            Mensagem mensagem = new Mensagem(
                    "TESTE_" + i,
                    "origem_teste",
                    String.format("%s:%d/coap/barramento", HOST_TESTE, PORTA_TESTE),
                    conteudo
            );

            clienteCoAP.enviarMensagem(mensagem);
        }

        boolean todasRecebidas = latchMultiplo.await(10, TimeUnit.SECONDS);
        assertTrue(todasRecebidas, "Todas as mensagens deveriam ter sido recebidas");
    }
}
