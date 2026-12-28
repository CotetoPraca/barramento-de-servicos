package br.edu.unifei.barramento.comandos;

import br.edu.unifei.barramento.Barramento;
import br.edu.unifei.modelos.mensagem.Mensagem;
import br.edu.unifei.utils.FileUtils;
import br.edu.unifei.utils.LogUtils;
import com.google.gson.JsonObject;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/**
 * Comando para enviar os arquivos base necessários para implementar os serviços.
 */
public class ComandoEnviarArquivosBase implements Comando {

    /**
     * Executa a busca, compactação e envio dos arquivos base necessários.
     *
     * @param mensagem   A {@link Mensagem} solicitando o envio dos arquivos.
     * @param barramento O {@link Barramento} responsável pelo gerenciamento do inventário de serviços.
     * @return Uma {@link Mensagem} contendo o bytecode dos arquivos base compactados ou um erro caso ocorra falha.
     */
    @Override
    public Mensagem executar(Mensagem mensagem, Barramento barramento) {
        JsonObject resultado = new JsonObject();

        try {
            File[] files = FileUtils.getFiles(
                    "modelos/mensagem/Mensagem.java",
                    "modelos/servico/Servico.java"
            );

            byte[] zipBytes = FileUtils.zipFiles(files);
            String zipBase64 = FileUtils.encodeToBase64(zipBytes);
            resultado.addProperty("resposta", zipBase64);

            Mensagem resposta = new Mensagem("ARQUIVOS_BASE", "barramento", mensagem.getOrigem(), resultado);
            resposta.copiarMetadataDe(mensagem);
            return resposta;

        } catch (FileNotFoundException e) {
            LogUtils.logError("Nenhum arquivo foi encontrado. Abortando envio.");

            resultado.addProperty("erro", "Erro ao encontrar os arquivos de base. " +
                    "Verifique as configurações do barramento.");

            Mensagem resposta = new Mensagem("ERRO_ENVIO", "barramento", mensagem.getOrigem(), resultado);
            resposta.copiarMetadataDe(mensagem);
            return resposta;

        } catch (IOException e) {
            LogUtils.logError("Erro ao compactar e codificar os arquivos. %s", e.getMessage());
            resultado.addProperty("erro", "Erro ao compactar e codificar os arquivos. " +
                    "Verifique as configurações do Barramento.");

            Mensagem resposta = new Mensagem("ERRO_CODIFICACAO", "barramento", mensagem.getOrigem(), resultado);
            resposta.copiarMetadataDe(mensagem);
            return resposta;
        }
    }
}
