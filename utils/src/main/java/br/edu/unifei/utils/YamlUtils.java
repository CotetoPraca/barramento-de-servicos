package br.edu.unifei.utils;

import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;

import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Classe utilitária para carregar e acessar arquivos YAML.
 * <p>
 *     O {@code YamlUtils} permite ler configurações de um arquivo YAML, seja ele externo (config.yml na raiz do
 *     projeto) ou o recurso interno presente no classpath do módulo {@code protocolos}. Fornece métodos para acessar
 *     valores aninhados de forma segura e com tipo definido ({@code String}, {@code int}, {@code boolean}), evitando
 *     casts manuais e verificações redundantes.
 * </p>
 * <p>
 *     Exemplo de uso:
 *     <pre>
 * Map&lt;String, Object&gt; config = YamlUtils.loadYamlConfig();
 * int port = YamlUtils.getInt(config, "mqtt.port", 1883);
 * String bind = YamlUtils.getString(config, "mqtt.bind", "127.0.0.1");
 * boolean enabled = YamlUtils.getBoolean(config, "mqtt.wildcard_subscription.enabled", true);
 *     </pre>
 * </p>
 */
public class YamlUtils {

    /**
     * Carrega o arquivo YAML de configuração.
     * <p>
     *     Primeiro tenta carregar o {@code config.yml} externo (na raiz do projeto).
     *     Se não existir, carrega o {@code config.yml} interno presente no classpath.
     * </p>
     * @return Um {@link Map} representando os dados do YAML.
     * @throws RuntimeException Se não for possível localizar ou ler o YAML.
     */
    public static Map<String, Object> loadYamlConfig() {
        LoadSettings settings = LoadSettings.builder().build();
        Load loader = new Load(settings);

        Path external = Path.of("config.yml");
        if (external.toFile().exists()) {
            try (InputStream in = Files.newInputStream(external)) {
                Object data = loader.loadFromInputStream(in);
                return safeMap(data);
            } catch (Exception ignored) { }
        }

        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream("config.yml")) {
            if (in == null) throw new IllegalStateException("config.yml não encontrado no classpath");
            Object data = loader.loadFromInputStream(in);
            return safeMap(data);
        } catch (Exception e) {
            throw new RuntimeException("Falha ao ler YAML", e);
        }
    }

    /**
     * Garante que o objeto lido do YAML é um {@link Map}&lt;String,Object&gt;.
     *
     * @param data Objeto lido do YAML.
     * @return Mapa seguro ou vazio caso o tipo seja diferente.
     */
    private static Map<String, Object> safeMap(Object data) {
        if (data instanceof Map<?, ?> map) {
            return map.entrySet().stream()
                    .filter(e -> e.getKey() instanceof String)
                    .collect(Collectors.toMap(
                            e -> (String) e.getKey(),
                            Map.Entry::getValue
                    ));
        }
        return Map.of();
    }

    /**
     * Acessa um valor aninhado no mapa utilizando path separado por pontos.
     *
     * @param map  Mapa base.
     * @param path Caminho para o valor (ex: "mqtt.queued_message.max_queue_size").
     * @param <T> Tipo esperado do valor.
     * @return Valor encontrado ou {@code null}.
     */
    @SuppressWarnings("unchecked")
    public static <T> T getNested(Map<String, Object> map, String path) {
        String[] parts = path.split("\\.");
        Object current = map;

        for (String part : parts) {
            if (!(current instanceof Map)) return null;
            current = ((Map<String, Object>) current).get(part);
            if (current == null) return null;
        }

        return (T) current;
    }

    /**
     * Obtém um valor inteiro do YAML, retornando um valor default caso não exista ou não seja numérico.
     *
     * @param config Mapa de configuração.
     * @param path   Caminho para o valor.
     * @param def    Valor default.
     * @return Valor inteiro ou {@code def}.
     */
    public static int getInt(Map<String, Object> config, String path, int def) {
        Object v = getNested(config, path);
        return (v instanceof Number n) ? n.intValue() : def;
    }

    /**
     * Obtém um valor String do YAML, retornando um valor default caso não exista.
     *
     * @param config Mapa de configuração.
     * @param path   Caminho para o valor.
     * @param def    Valor default.
     * @return Valor String ou {@code def}.
     */
    public static String getString(Map<String, Object> config, String path, String def) {
        Object v = getNested(config, path);
        return v != null ? v.toString() : def;
    }

    /**
     * Obtém um valor booleano do YAML, retornando um valor default caso não exista ou não seja booleano.
     *
     * @param config Mapa de configuração.
     * @param path   Caminho para o valor.
     * @param def    Valor default.
     * @return Valor booleano ou {@code def}.
     */
    public static boolean getBoolean(Map<String, Object> config, String path, boolean def) {
        Object v = getNested(config, path);
        return (v instanceof Boolean b) ? b : def;
    }
}
