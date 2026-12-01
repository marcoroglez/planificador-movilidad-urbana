package movilidad;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Sirve la aplicación y su API en la interfaz local de la máquina. */
public final class ServidorWeb {
    private static final int LIMITE_CUERPO = 4096;
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private static final Map<String, String> RECURSOS = Map.of(
            "/index.html", "text/html", "/estilos.css", "text/css",
            "/app.js", "text/javascript", "/grafo.js", "text/javascript", "/dinamica.js", "text/javascript",
            "/fuente.woff2", "font/woff2");

    /** O(1). El lanzador y las pruebas usan los métodos estáticos. */
    private ServidorWeb() { }

    /** Tiempo esperado O(B + V + E) para cargar B bytes de red antes de escuchar. */
    public static void main(String[] args) {
        try {
            if (args.length > 2) {
                throw new IllegalArgumentException("Uso: movilidad.ServidorWeb [archivo.json] [puerto]");
            }
            Path archivo = Path.of(args.length > 0 ? args[0] : "datos/cdmx.json");
            int puerto = args.length > 1 ? Integer.parseInt(args[1]) : 8080;
            HttpServer servidor = iniciar(CargadorRed.cargar(archivo), puerto, Path.of("web"));
            System.out.println("Abre http://127.0.0.1:" + servidor.getAddress().getPort() + "/ en el navegador.");
            System.out.println("Para detener el servidor, presiona Ctrl+C en esta terminal.");
        } catch (IOException | IllegalArgumentException error) {
            System.err.println("No se pudo iniciar el servidor: " + error.getMessage());
            System.exit(1);
        }
    }

    /** Costo de inicializar la simulación. Puerto cero asigna un puerto libre. */
    public static HttpServer iniciar(CargadorRed.Red red, int puerto, Path carpetaWeb) throws IOException {
        if (puerto < 0 || puerto > 65535) {
            throw new IllegalArgumentException("El puerto debe estar entre 0 y 65535.");
        }
        if (!Files.isRegularFile(carpetaWeb.resolve("index.html"))) {
            throw new IOException("Falta index.html en " + carpetaWeb.toAbsolutePath());
        }
        SimulacionTrafico simulacion = new SimulacionTrafico(red);
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext("/", intercambio -> atender(intercambio, carpetaWeb, simulacion));
        servidor.start();
        return servidor;
    }

    /** Costo de la consulta o del archivo solicitado, más O(B) para enviar B bytes. */
    private static void atender(HttpExchange intercambio, Path carpetaWeb, SimulacionTrafico simulacion) throws IOException {
        try (intercambio) {
            String ruta = intercambio.getRequestURI().getPath();
            if (ruta.equals("/")) ruta = "/index.html";
            boolean escritura = ruta.equals("/api/tramo") || ruta.equals("/api/simulacion");
            String metodo = escritura ? "POST" : "GET";
            if (!intercambio.getRequestMethod().equals(metodo)) {
                intercambio.getResponseHeaders().set("Allow", metodo);
                enviarJson(intercambio, 405, Map.of("error", "Esta dirección solo acepta " + metodo + "."));
                return;
            }
            String tipo = RECURSOS.get(ruta);
            if (tipo != null) {
                Path archivo = carpetaWeb.resolve(ruta.substring(1));
                if (!Files.isRegularFile(archivo)) {
                    enviarJson(intercambio, 404, Map.of("error", "Archivo web no disponible."));
                } else {
                    enviar(intercambio, 200, tipo, Files.readAllBytes(archivo));
                }
                return;
            }
            try {
                if (escritura) {
                    if (!esLocal(intercambio)) {
                        enviarJson(intercambio, 403, Map.of("error", "La edición se realiza desde el servidor local."));
                        return;
                    }
                    String contenido = intercambio.getRequestHeaders().getFirst("Content-Type");
                    if (contenido == null || !contenido.split(";", 2)[0].strip().equalsIgnoreCase("application/json")) {
                        enviarJson(intercambio, 415, Map.of("error", "Envía los datos como application/json."));
                        return;
                    }
                    byte[] cuerpo = intercambio.getRequestBody().readNBytes(LIMITE_CUERPO + 1);
                    if (cuerpo.length > LIMITE_CUERPO) {
                        enviarJson(intercambio, 413, Map.of("error", "El mensaje excede 4096 bytes."));
                        return;
                    }
                    JsonNode datos = JSON.readTree(cuerpo);
                    if (datos == null || !datos.isObject()) {
                        throw new IllegalArgumentException("Se necesita un objeto JSON.");
                    }
                    enviarJson(intercambio, 200, estado(modificar(simulacion, ruta, datos)));
                    return;
                }
                SimulacionTrafico.Vista vista = simulacion.vista();
                ConsultasWeb consultas = new ConsultasWeb(vista);
                Map<String, String> parametros = parametros(intercambio.getRequestURI().getRawQuery());
                Object respuesta = switch (ruta) {
                    case "/api/estado" -> estado(vista);
                    case "/api/red" -> consultas.red();
                    case "/api/buscar" -> consultas.buscar(parametros.get("q"));
                    case "/api/conectividad" -> consultas.conectividad(parametros.get("origen"));
                    case "/api/ruta" -> consultas.ruta(parametros);
                    default -> null;
                };
                if (respuesta == null) {
                    enviarJson(intercambio, 404, Map.of("error", "Dirección desconocida."));
                } else {
                    enviarJson(intercambio, 200, respuesta);
                }
            } catch (JsonProcessingException error) {
                enviarJson(intercambio, 400, Map.of("error", "El documento JSON no es válido."));
            } catch (IllegalArgumentException error) {
                enviarJson(intercambio, 400, Map.of("error", error.getMessage()));
            }
        }
    }

    /** O(1) para las cabeceras locales. Un cliente de consola puede omitir Origin. */
    private static boolean esLocal(HttpExchange intercambio) {
        String host = intercambio.getRequestHeaders().getFirst("Host");
        int puerto = intercambio.getLocalAddress().getPort();
        boolean permitido = ("127.0.0.1:" + puerto).equalsIgnoreCase(host) || ("localhost:" + puerto).equalsIgnoreCase(host)
                || (puerto == 80 && ("127.0.0.1".equals(host) || "localhost".equalsIgnoreCase(host)));
        String origen = intercambio.getRequestHeaders().getFirst("Origin");
        return permitido && (origen == null || ("http://" + host).equalsIgnoreCase(origen));
    }

    /** O(1). Se puede consultar el estado del reloj sin enviar todo el grafo. */
    private static Object estado(SimulacionTrafico.Vista vista) {
        return Map.of("version", vista.version(), "paso", vista.paso(), "automatico", vista.automatico(),
                "intervaloSegundos", SimulacionTrafico.INTERVALO_SEGUNDOS);
    }

    /** O(B) para validar B bytes más el costo de la operación solicitada. */
    private static SimulacionTrafico.Vista modificar(SimulacionTrafico simulacion, String ruta, JsonNode datos) {
        if (ruta.equals("/api/simulacion")) {
            if (datos.size() != 1 || !datos.path("accion").isTextual()) {
                throw new IllegalArgumentException("Indica la acción de simulación.");
            }
            return switch (datos.get("accion").textValue()) {
                case "avanzar" -> simulacion.avanzar();
                case "automatico" -> simulacion.automatico(true);
                case "pausar" -> simulacion.automatico(false);
                case "restablecer" -> simulacion.restablecer();
                default -> throw new IllegalArgumentException("Acción de simulación desconocida.");
            };
        }
        Set<String> permitidos = Set.of("id", "abierta", "tiempoMin");
        datos.fieldNames().forEachRemaining(nombre -> {
            if (!permitidos.contains(nombre)) throw new IllegalArgumentException("Campo desconocido: " + nombre);
        });
        if (!datos.path("id").isTextual() || datos.get("id").textValue().isBlank()
                || (!datos.has("abierta") && !datos.has("tiempoMin"))) {
            throw new IllegalArgumentException("Indica el ID del tramo y su estado o tiempo efectivo.");
        }
        Boolean abierta = null;
        Double tiempo = null;
        if (datos.has("abierta")) {
            if (!datos.get("abierta").isBoolean()) throw new IllegalArgumentException("abierta debe ser true o false.");
            abierta = datos.get("abierta").booleanValue();
        }
        if (datos.has("tiempoMin")) {
            JsonNode n = datos.get("tiempoMin");
            if (!n.isNumber() || !Double.isFinite(n.doubleValue()) || n.doubleValue() < 0) {
                throw new IllegalArgumentException("tiempoMin debe ser un número finito mayor o igual que cero.");
            }
            tiempo = n.doubleValue();
        }
        return simulacion.modificar(datos.get("id").textValue(), abierta, tiempo);
    }

    /** O(Q) esperado, tiempo y espacio para Q caracteres de parámetros. */
    private static Map<String, String> parametros(String query) {
        Map<String, String> valores = new HashMap<>();
        if (query == null || query.isEmpty()) return valores;
        for (String par : query.split("&")) {
            int igual = par.indexOf('=');
            if (igual <= 0) throw new IllegalArgumentException("Parámetro incompleto.");
            String clave = URLDecoder.decode(par.substring(0, igual), StandardCharsets.UTF_8);
            String valor = URLDecoder.decode(par.substring(igual + 1), StandardCharsets.UTF_8);
            if (valores.putIfAbsent(clave, valor) != null) {
                throw new IllegalArgumentException("Parámetro repetido: " + clave);
            }
        }
        return valores;
    }

    /** O(B) en tiempo y espacio para producir los B bytes del JSON. */
    private static void enviarJson(HttpExchange intercambio, int estado, Object contenido) throws IOException {
        enviar(intercambio, estado, "application/json", JSON.writeValueAsBytes(contenido));
    }

    /** O(B) en tiempo para enviar B bytes. El arreglo ya está formado. */
    private static void enviar(HttpExchange intercambio, int estado, String tipo, byte[] contenido) throws IOException {
        intercambio.getResponseHeaders().set("Content-Type", tipo.startsWith("font/") ? tipo : tipo + "; charset=utf-8");
        intercambio.getResponseHeaders().set("Cache-Control", "no-store");
        intercambio.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        intercambio.sendResponseHeaders(estado, contenido.length);
        intercambio.getResponseBody().write(contenido);
    }
}
