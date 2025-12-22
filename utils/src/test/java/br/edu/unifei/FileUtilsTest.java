package br.edu.unifei;

import br.edu.unifei.utils.FileUtils;
import org.junit.jupiter.api.*;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class FileUtilsTest {

    @Order(1)
    @Test
    @DisplayName("Deve lançar exceção se o arquivo não existir")
    void deveLancarExcecaoSeArquivoNaoExistir() {
        File[] files = {new File("nao_existe.txt")};
        assertThrows(FileNotFoundException.class, () -> FileUtils.zipFiles(files));
    }

    @Order(2)
    @Test
    @DisplayName("Deve zipar arquivos corretamente")
    void deveZiparArquivosCorretamente() throws IOException {
        File[] files = {new File("src/test/resources/test.txt")};
        byte[] zip = FileUtils.zipFiles(files);
        assertNotNull(zip);
        assertTrue(zip.length > 0);
    }

    @Order(3)
    @Test
    @DisplayName("Deve codificar o array de bytes para Base64 corretamente")
    void deveCodificarParaBase64Corretamente() {
        byte[] input = "teste".getBytes(StandardCharsets.UTF_8);
        String result = FileUtils.encodeToBase64(input);
        assertNotNull(result, "O resultado não deveria ser nulo");
        assertEquals("dGVzdGU=", result);
    }

    @Order(4)
    @Test
    @DisplayName("Deve decodificar a string em Base64 corretamente")
    void deveDecodificarStringEmBase64Corretamente() {
        String input = "dGVzdGU=";
        byte[] result = FileUtils.decodeFromBase64(input);
        assertNotNull(result, "O resultado não deveria ser nulo");
        assertArrayEquals("teste".getBytes(StandardCharsets.UTF_8), result);
    }
}
