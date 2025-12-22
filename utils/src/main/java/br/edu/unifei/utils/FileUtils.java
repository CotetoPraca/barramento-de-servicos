package br.edu.unifei.utils;

import java.io.*;
import java.util.Base64;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Classe utilitária para manipulação de arquivos.
 * <p>
 * Fornece métodos para compactação ZIP, codificação Base64 e localização de recursos.
 * </p>
 */
public class FileUtils {

    private static final int BUFFER_SIZE = 8192; // 8 KB

    /**
     * Compacta arquivos ZIP e codifica o resultado em Base64.
     * <p>
     * Combinação de {@link #zipFiles(File[])} e {@link #encodeToBase64(byte[])} por conveniência.
     * </p>
     *
     * @param files Array de arquivos a serem compactados. Não pode ser nulo.
     * @return String codificada em Base64 representando o ZIP.
     * @throws IOException              Se ocorrer um erro ao ler ou escrever os arquivos.
     * @throws IllegalArgumentException Se {@code files} for nulo ou vazio.
     */
    public static String zipAndEncodeFiles(File[] files) throws IOException {
        byte[] zipBytes = zipFiles(files);
        return encodeToBase64(zipBytes);
    }

    /**
     * Compacta uma lista de arquivos em formato ZIP.
     *
     * @param files Array de arquivos a serem compactados. Não pode ser nulo.
     * @return Array de bytes representando o conteúdo do arquivo ZIP.
     * @throws IOException              Se ocorrer erro ao ler ou escrever arquivos.
     * @throws IllegalArgumentException Se {@code files} for nulo ou vazio.
     * @throws FileNotFoundException    Se algum arquivo não existir.
     */
    public static byte[] zipFiles(File[] files) throws IOException {
        Objects.requireNonNull(files, "Array de arquivos não pode ser nulo");

        if (files.length == 0) {
            throw new IllegalArgumentException("Array de arquivos não pode ser vazio");
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            for (File file : files) {
                validateFileExists(file);
                String relativePath = buildRelativePath(file);
                addFileToZip(zos, file, relativePath);
            }
        }
        return baos.toByteArray();
    }

    /**
     * Codifica um array de bytes em Base64.
     *
     * @param data Array de bytes a ser codificado. Não pode ser nulo.
     * @return String codificada em Base64.
     * @throws IllegalArgumentException Se {@code data} for nulo.
     */
    public static String encodeToBase64(byte[] data) {
        Objects.requireNonNull(data, "Dados não podem ser nulos");
        return Base64.getEncoder().encodeToString(data);
    }

    /**
     * Decodifica uma string Base64 em array de bytes.
     *
     * @param base64String String em Base64 a ser decoficada. Não pode ser nula.
     * @return Array de bytes decoficado.
     * @throws IllegalArgumentException Se {@code base64String} for nula ou inválida.
     */
    public static byte[] decodeFromBase64(String base64String) {
        Objects.requireNonNull(base64String, "String Base64 não pode ser nula");
        try {
            return Base64.getDecoder().decode(base64String);
        } catch (IllegalArgumentException e) {
            LogUtils.logError("Erro ao decodificar Base64: %s", e.getMessage());
            throw new IllegalArgumentException("String Base64 inválida", e);
        }
    }

    /**
     * Adiciona um arquivo a {@link ZipOutputStream}.
     *
     * @param zos       O {@link ZipOutputStream} onde o arquivo será adicionado.
     * @param file      O arquivo a ser adicionado.
     * @param entryName O nome desejado para o arquivo ZIP gerado.
     * @throws IOException Se ocorrer um erro ao ler ou escrever o arquivo.
     */
    private static void addFileToZip(ZipOutputStream zos, File file, String entryName) throws IOException {
        try (FileInputStream fis = new FileInputStream(file)) {
            BufferedInputStream bis = new BufferedInputStream(fis, BUFFER_SIZE);

            ZipEntry zipEntry = new ZipEntry(entryName);
            zipEntry.setTime(file.lastModified());
            zos.putNextEntry(zipEntry);

            byte[] buffer = new byte[BUFFER_SIZE];
            int length;
            while ((length = bis.read(buffer)) > 0) {
                zos.write(buffer, 0, length);
            }

            zos.closeEntry();
        }
    }

    /**
     * Valida se um arquivo existe.
     *
     * @param file Arquivo a ser validado.
     * @throws FileNotFoundException    Se o arquivo não existir.
     * @throws IllegalArgumentException Se {@code file} for nulo, não for um arquivo ou não tiver permissão de leitura.
     */
    private static void validateFileExists(File file) throws FileNotFoundException {
        Objects.requireNonNull(file, "Arquivo não pode ser nulo");

        if (!file.exists()) {
            LogUtils.logError("Arquivo não encontrado: %s", file.getAbsolutePath());
            throw new FileNotFoundException("Arquivo não existe: " + file.getAbsolutePath());
        }

        if (!file.isFile()) {
            LogUtils.logError("Caminho não é um arquivo: %s", file.getAbsolutePath());
            throw new IllegalArgumentException("Caminho não é um arquivo: " + file.getAbsolutePath());
        }

        if (!file.canRead()) {
            LogUtils.logError("Arquivo sem permissão de leitura: %s", file.getAbsolutePath());
            throw new IllegalArgumentException("Arquivo sem permissão de leitura: " + file.getAbsolutePath());
        }
    }

    /**
     * Constrói o caminho relativo de um arquivo para uso no ZIP.
     *
     * @param file Arquivo para extrair o caminho relativo.
     * @return Caminho relativo no formato {@code diretório/arquivo.ext}
     */
    private static String buildRelativePath(File file) {
        File parent = file.getParentFile();
        if (parent == null) {
            return file.getName();
        }
        return parent.getName() + "/" + file.getName();
    }

    /**
     * Localiza no diretório do projeto e retorna um array de arquivos com base nos nomes fornecidos.
     *
     * @param fileNames Os nomes dos arquivos a serem localizados.
     * @return Array de objetos {@link File} representando os arquivos localizados.
     * @throws IllegalArgumentException Se {@code fileName} for nulo ou vazio.
     * @throws FileNotFoundException    Se algum arquivo não for encontrado.
     */
    public static File[] getFiles(String... fileNames) throws FileNotFoundException {
        Objects.requireNonNull(fileNames, "Nomes dos arquivos não podem ser nulos");

        if (fileNames.length == 0) {
            LogUtils.logError("Lista do nome de arquivos está vazia. Deve fornecer pelo menos um nome.");
            throw new IllegalArgumentException("Deve fornecer pelo menos um nome de arquivo");
        }

        String basePath = getResourcePath();
        File[] files = new File[fileNames.length];

        for (int i = 0; i < fileNames.length; i++) {
            Objects.requireNonNull(fileNames[i], "Nome de arquivo não pode ser nulo");
            files[i] = new File(basePath, fileNames[i]);
        }

        for (File file : files) {
            validateFileExists(file);
        }

        return files;
    }

    /**
     * Obtém o caminho do diretório de recursos dentro do projeto.
     *
     * @return O caminho absoluto do diretório de recursos.
     * @throws IllegalStateException Se o diretório de recursos não for encontrado.
     */
    static String getResourcePath() {
        String basePath = System.getProperty("user.dir");
        File projectRoot = new File(basePath);
        File nucleoDir = new File(projectRoot, "nucleo/src/main/java/br/edu/unifei");

        if (!nucleoDir.exists()) {
            LogUtils.logError("Diretório de recursos não encontrado: %s", nucleoDir.getAbsolutePath());
            throw new IllegalStateException("Diretório de recursos não encontrado: " + nucleoDir.getAbsolutePath());
        }

        return nucleoDir.getAbsolutePath();
    }
}
