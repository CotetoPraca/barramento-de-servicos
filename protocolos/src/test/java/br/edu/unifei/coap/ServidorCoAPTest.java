package br.edu.unifei.coap;

import br.edu.unifei.modelos.mensagem.Mensagem;
import com.google.gson.JsonObject;
import org.eclipse.californium.core.CoapClient;
import org.eclipse.californium.core.CoapResponse;
import org.eclipse.californium.core.coap.CoAP;
import org.eclipse.californium.core.coap.MediaTypeRegistry;
import org.eclipse.californium.core.coap.Request;
import org.junit.jupiter.api.*;
import org.mockito.MockitoAnnotations;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class ServidorCoAPTest {

    private static final int PORTA_TESTE = 5683;
    private static final String HOST_TESTE = "localhost";
    private static final String URI_TESTE = String.format("coap://%s:%d/coap/barramento", HOST_TESTE, PORTA_TESTE);

    private ServidorCoAP servidorCoAP;
    private ProtocoloCoAP protocoloCoAPMock;
    private ControladorDoProtocoloCoAP controladorMock;

    private AutoCloseable mocks;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);

        protocoloCoAPMock = mock(ProtocoloCoAP.class);
        controladorMock = mock(ControladorDoProtocoloCoAP.class);

        when(protocoloCoAPMock.getControlador()).thenReturn(controladorMock);

        servidorCoAP = new ServidorCoAP(protocoloCoAPMock);

        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @AfterEach
    void tearDown() throws Exception {
        if (servidorCoAP != null) {
            servidorCoAP.parar();
        }
        if (mocks != null) {
            mocks.close();
        }
    }

    @Test
    @Order(1)
    @DisplayName("Deve inicializar servidor com sucesso")
    void deveInicializarServidorComSucesso() {
        assertNotNull(servidorCoAP, "Servidor não deveria ser nulo");
    }

    @Test
    @Order(2)
    @DisplayName("Deve receber mensagem POST e processar corretamente")
    void deveReceberMensagemPOSTComSucesso() throws Exception {
        JsonObject conteudo = new JsonObject();
        conteudo.addProperty("teste", "valor");

        Mensagem mensagem = new Mensagem(
                "ENVIAR_MENSAGEM",
                "cliente_teste",
                "destino_teste",
                conteudo
        );

        CountDownLatch latch = new CountDownLatch(1);

        doAnswer(invocationOnMock -> {
            latch.countDown();
            return null;
        }).when(controladorMock).adicionarMensagemAFila(any(Mensagem.class));

        CoapClient cliente = new CoapClient(URI_TESTE);
        Request request = Request.newPost();
        request.setPayload(mensagem.toJson());
        request.getOptions().setContentFormat(MediaTypeRegistry.APPLICATION_JSON);

        CoapResponse response = cliente.advanced(request);
        cliente.shutdown();

        assertNotNull(response, "Resposta não deveria ser nula");
        assertEquals(CoAP.ResponseCode.CHANGED, response.getCode(),
                "Código de resposta deveria ser CHANGED");

        boolean mensagemProcessada = latch.await(5, TimeUnit.SECONDS);
        assertTrue(mensagemProcessada, "Mensagem deveria ter sido adicionada à fila");

        verify(controladorMock, times(1)).adicionarMensagemAFila(any(Mensagem.class));
    }

    @Test
    @Order(3)
    @DisplayName("Deve retornar BAD_REQUEST quando destino está vazio em ENVIAR_MENSAGEM")
    void deveRetornarBadRequestQuandoDestinoVazio() throws Exception {
        JsonObject conteudo = new JsonObject();
        conteudo.addProperty("dados", "teste");

        Mensagem mensagem = new Mensagem(
                "ENVIAR_MENSAGEM",
                "cliente_teste",
                "",
                conteudo
        );

        CoapClient cliente = new CoapClient(URI_TESTE);
        Request request = Request.newPost();
        request.setPayload(mensagem.toJson());
        request.getOptions().setContentFormat(MediaTypeRegistry.APPLICATION_JSON);

        CoapResponse response = cliente.advanced(request);
        cliente.shutdown();

        assertNotNull(response, "Resposta não deveria ser nula");
        assertEquals(CoAP.ResponseCode.BAD_REQUEST, response.getCode(),
                "Código de resposta deveria ser BAD_REQUEST quando o destino está vazio");

        verify(protocoloCoAPMock, times(1)).enviarMensagem(any(Mensagem.class));

        verify(controladorMock, times(0)).adicionarMensagemAFila(any(Mensagem.class));
    }

    @Test
    @Order(4)
    @DisplayName("Deve adicionar timestamp ao metadata da mensagem")
    void deveAdicionarTimestampAoMetadata() throws Exception {
        JsonObject conteudo = new JsonObject();
        conteudo.addProperty("dados", "teste");

        Mensagem mensagem = new Mensagem(
                "ACAO_QUALQUER",
                "cliente_teste",
                "destino_teste",
                conteudo
        );

        CountDownLatch latch = new CountDownLatch(1);

        doAnswer(invocationOnMock -> {
            Mensagem mensagemRecebida = invocationOnMock.getArgument(0);

            assertNotNull(mensagemRecebida.getMetadata(), "Metadata não deveria ser nulo");
            assertTrue(mensagemRecebida.getMetadata().has("timestamp_bus_msg_recebida_cliente"),
                    "Timestamp deveria ter sido adicionado ao metadata");

            latch.countDown();
            return null;
        }).when(controladorMock).adicionarMensagemAFila(any(Mensagem.class));

        CoapClient cliente = new CoapClient(URI_TESTE);
        Request request = Request.newPost();
        request.setPayload(mensagem.toJson());
        request.getOptions().setContentFormat(MediaTypeRegistry.APPLICATION_JSON);

        CoapResponse response = cliente.advanced(request);
        cliente.shutdown();

        assertNotNull(response);
        assertEquals(CoAP.ResponseCode.CHANGED, response.getCode());

        boolean mensagemProcessada = latch.await(5, TimeUnit.SECONDS);
        assertTrue(mensagemProcessada, "Mensagem deveria ter sido processada");
    }


    @Test
    @Order(5)
    @DisplayName("Deve retornar INTERNAL_SERVER_ERROR quando ocorrer exceção")
    void deveRetornarInternalServerErrorQuandoOcorrerExecao() throws Exception {
        String jsonInvalido = "{invalid_json}";

        CoapClient cliente = new CoapClient(URI_TESTE);
        Request request = Request.newPost();
        request.setPayload(jsonInvalido);
        request.getOptions().setContentFormat(MediaTypeRegistry.APPLICATION_JSON);

        CoapResponse response = cliente.advanced(request);
        cliente.shutdown();

        assertNotNull(response, "Resposta não deveria ser nula");
        assertEquals(CoAP.ResponseCode.INTERNAL_SERVER_ERROR, response.getCode(),
                "Código de resposta deveria ser INTERNAL_SERVER_ERROR");
    }

    @Test
    @Order(6)
    @DisplayName("Deve processar múltiplas mensagens concorrentemente")
    void deveProcessarMultiplasMensagensConcorrentemente() throws Exception {
        int numMensagens = 5;
        CountDownLatch latch = new CountDownLatch(numMensagens);

        doAnswer(invocationOnMock -> {
            latch.countDown();
            return null;
        }).when(controladorMock).adicionarMensagemAFila(any(Mensagem.class));

        Thread[] threads = new Thread[numMensagens];
        for (int i = 0; i < numMensagens; i++) {
            final int index = i;
            threads[i] = new Thread(() -> {
                try {
                    JsonObject conteudo = new JsonObject();
                    conteudo.addProperty("mensagem", index);

                    Mensagem mensagem = new Mensagem(
                            "TESTE_" + index,
                            "cliente_" + index,
                            "destino_" + index,
                            conteudo
                    );

                    CoapClient cliente = new CoapClient(URI_TESTE);
                    Request request = Request.newPost();
                    request.setPayload(mensagem.toJson());
                    request.getOptions().setContentFormat(MediaTypeRegistry.APPLICATION_JSON);

                    cliente.advanced(request);
                    cliente.shutdown();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
            threads[i].start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        boolean todasProcessadas = latch.await(10, TimeUnit.SECONDS);
        assertTrue(todasProcessadas, "Todas as mensagens deveriam ter sido processadas");

        verify(controladorMock, times(numMensagens)).adicionarMensagemAFila(any(Mensagem.class));
    }

    @Test
    @Order(7)
    @DisplayName("Deve para servidor corretamente")
    void devePararServidorCorretamente() {
        assertDoesNotThrow(() -> servidorCoAP.parar(), "Não deveria lançar exceção ao parar o servidor");
    }
}
