package movilidad;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;

/** Pruebas de lo que recibe el navegador desde el servidor HTTP de Java. */
public final class PruebasEtapa4 {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient CLIENTE = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();
    private static final Path WEB = Path.of("web");
    private static int aprobadas;
    private final String base;

    /** O(1). Usa el puerto libre que Windows asignó al iniciar el servidor. */
    private PruebasEtapa4(HttpServer servidor) {
        base = "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    /** Costo de dos cargas y un número fijo de consultas web. */
    public static void main(String[] args) throws IOException, InterruptedException {
        aprobadas = 0;
        HttpServer servidor = ServidorWeb.iniciar(CargadorRed.cargar(Path.of("datos", "cdmx.json")), 0, WEB);
        try {
            PruebasEtapa4 pruebas = new PruebasEtapa4(servidor);
            pruebas.archivos();
            pruebas.redYRecorridos();
            pruebas.rutas();
            pruebas.errores();
        } finally {
            servidor.stop(0);
        }
        HttpServer minima = ServidorWeb.iniciar(CargadorRed.cargar(Path.of("datos", "red-minima.json")), 0, WEB);
        try {
            new PruebasEtapa4(minima).redIntercambiable();
        } finally {
            minima.stop(0);
        }
        System.out.println("Total de comprobaciones de la etapa 4: " + aprobadas);
    }

    /** O(B) para leer y contrastar los B bytes de los recursos locales. */
    private void archivos() throws IOException, InterruptedException {
        for (String nombre : List.of("index.html", "estilos.css", "app.js", "grafo.js")) {
            HttpResponse<String> respuesta = peticion("GET", nombre.equals("index.html") ? "/" : "/" + nombre);
            String tipo = respuesta.headers().firstValue("Content-Type").orElse("");
            boolean tipoCorrecto;
            if (nombre.endsWith(".html")) tipoCorrecto = tipo.startsWith("text/html");
            else if (nombre.endsWith(".css")) tipoCorrecto = tipo.startsWith("text/css");
            else tipoCorrecto = tipo.startsWith("text/javascript") || tipo.startsWith("application/javascript");
            comprobar(respuesta.statusCode() == 200 && tipoCorrecto && !respuesta.body().isBlank()
                    && respuesta.body().equals(Files.readString(WEB.resolve(nombre))),
                    nombre + " llega completo con un tipo de contenido compatible con el navegador");
        }
        HttpRequest fuente = HttpRequest.newBuilder(URI.create(base + "/fuente.woff2"))
                .timeout(Duration.ofSeconds(10)).GET().build();
        HttpResponse<byte[]> respuesta = CLIENTE.send(fuente, HttpResponse.BodyHandlers.ofByteArray());
        comprobar(respuesta.statusCode() == 200 && respuesta.body().length > 0
                        && respuesta.headers().firstValue("Content-Type").orElse("").startsWith("font/woff2")
                        && Arrays.equals(respuesta.body(), Files.readAllBytes(WEB.resolve("fuente.woff2"))),
                "la tipografía se recibe de esta máquina como un archivo WOFF2 completo");
    }

    /** Costo de las consultas de búsqueda y recorridos más O(V + E) por el inventario. */
    private void redYRecorridos() throws IOException, InterruptedException {
        JsonNode red = get("/api/red");
        comprobar(red.path("nombre").asText().contains("CDMX") && red.path("vertices").size() == 6
                        && red.path("aristas").size() == 12, "la API publica el inventario de CDMX");
        JsonNode bel = porId(red.path("vertices"), "BEL");
        comprobar(bel.path("nombre").asText().equals("Palacio de Bellas Artes")
                        && bel.path("latitud").isNumber() && bel.path("longitud").isNumber(),
                "un nodo incluye el nombre y las coordenadas para dibujarlo");
        JsonNode auto = porId(red.path("aristas"), "A01");
        JsonNode cierre = porId(red.path("aristas"), "A03").path("abierta");
        comprobar(auto.path("origen").asText().equals("BEL") && auto.path("destino").asText().equals("HID")
                        && auto.path("modo").asText().equals("AUTOMOVIL") && auto.path("tiempoMin").asDouble() == 4.5
                        && auto.path("abierta").asBoolean() && cierre.isBoolean() && !cierre.booleanValue(),
                "las conexiones exponen su dirección, tiempo con tráfico y estado de apertura");
        comprobar(ids(get("/api/buscar?q=Palacio%20de%20Bellas").path("ids"), "BEL")
                        && ids(get("/api/buscar?q=Revoluci%C3%B3n").path("ids"), "REV")
                        && ids(get("/api/buscar?q=ningunresultado").path("ids")),
                "la búsqueda HTTP admite espacios, acentos y resultados vacíos");
        JsonNode conexiones = get("/api/conectividad?origen=BEL");
        comprobar(ids(conexiones.path("bfs"), "BEL", "HID", "BAL", "REV")
                        && ids(conexiones.path("dfs"), "BEL", "HID", "REV", "BAL"),
                "BFS y DFS entregan su orden de visita por ID");
        comprobar(ids(conexiones.path("inalcanzables"), "ZOC", "AIS") && ids(conexiones.path("aisladas"), "AIS")
                        && ids(get("/api/conectividad").path("aisladas"), "AIS"),
                "la API distingue inalcanzables desde BEL y aisladas en toda la red");
    }

    /** Un número fijo de búsquedas por distancia, tiempo y cambios, más el recorrido de los resultados. */
    private void rutas() throws IOException, InterruptedException {
        String viaje = "/api/ruta?origen=BEL&destino=HID";
        JsonNode distancia = get(viaje);
        JsonNode par = distancia.path("resultados");
        comprobar(par.size() == 2 && distancia.path("coinciden").asBoolean()
                        && ids(par.path(0).path("tramos"), "P01") && ids(par.path(1).path("tramos"), "P01")
                        && par.path(0).path("distanciaKm").asDouble() == 0.9
                        && par.path(0).path("tiempoMin").asDouble() == 12,
                "la consulta predeterminada compara los algoritmos y resalta P01 por distancia");
        comprobar(par.findValuesAsText("algoritmo").containsAll(List.of("DIJKSTRA", "ASTAR"))
                        && par.path(0).path("expandidos").asInt() > 0 && par.path(0).path("evaluadas").asInt() > 0
                        && par.path(0).path("tiempoMs").isNumber() && par.path(0).path("tiempoMs").asDouble() >= 0,
                "la comparación devuelve el nombre de los dos algoritmos y métricas del cálculo");
        JsonNode rapido = get(viaje + "&criterio=TIEMPO&algoritmo=ASTAR").path("resultados");
        comprobar(rapido.size() == 1 && rapido.path(0).path("algoritmo").asText().equals("ASTAR")
                        && ids(rapido.path(0).path("tramos"), "T01") && rapido.path(0).path("tiempoMin").asDouble() == 4,
                "A* por tiempo cambia el resaltado a T01, entre los mismos extremos");
        JsonNode coche = get(viaje + "&perfil=AUTOMOVIL&criterio=TIEMPO&algoritmo=DIJKSTRA").path("resultados").path(0);
        comprobar(ids(coche.path("tramos"), "A01") && coche.path("tiempoMin").asDouble() == 4.5
                        && coche.path("costo").asDouble() == 3 && coche.path("transbordos").isNull(),
                "el automóvil selecciona A01 con tráfico y costo por tramo");
        String balderas = "/api/ruta?origen=ZOC&destino=BAL&criterio=";
        JsonNode corto = get(balderas + "TIEMPO").path("resultados").path(0);
        JsonNode cambios = get(balderas + "TRANSBORDOS").path("resultados").path(0);
        comprobar(ids(corto.path("tramos"), "T03", "T05") && corto.path("transbordos").asInt(-1) == 1
                        && corto.path("tiempoMin").asDouble() == 12.5,
                "el viaje más rápido a Balderas informa un cambio de línea");
        comprobar(ids(cambios.path("tramos"), "P03", "T05") && cambios.path("transbordos").asInt(-1) == 0
                        && cambios.path("tiempoMin").asDouble() == 22.5,
                "el viaje con menos cambios incluye la caminata y una sola línea");
        JsonNode cierre = get("/api/ruta?origen=REV&destino=HID&perfil=AUTOMOVIL");
        JsonNode sinRuta = cierre.path("resultados").path(0);
        comprobar(cierre.path("coinciden").asBoolean() && sinRuta.path("encontrada").isBoolean()
                        && !sinRuta.path("encontrada").asBoolean() && ids(sinRuta.path("tramos"))
                        && sinRuta.path("distanciaKm").isNull() && sinRuta.path("tiempoMin").isNull(),
                "una conexión cerrada deja el destino sin ruta para ese perfil");
        JsonNode identidad = get("/api/ruta?origen=AIS&destino=AIS").path("resultados").path(0);
        comprobar(identidad.path("encontrada").asBoolean() && ids(identidad.path("tramos"))
                        && identidad.path("tiempoMin").asDouble(-1) == 0,
                "un viaje al propio origen se distingue de un destino inalcanzable");
    }

    /** Costo de solicitudes de tamaño acotado que verifican el estado HTTP y su mensaje. */
    private void errores() throws IOException, InterruptedException {
        error("GET", "/api/ruta?origen=BEL", 400);
        error("GET", "/api/ruta?origen=BEL&destino=NO_EXISTE", 400);
        error("GET", "/api/ruta?origen=BEL&destino=HID&criterio=TRANSBORDOS&perfil=AUTOMOVIL", 400);
        error("GET", "/api/inexistente", 404);
        error("POST", "/api/red", 405);
    }

    /** Costo de leer y buscar en la segunda red, que tiene dos puntos y un tramo. */
    private void redIntercambiable() throws IOException, InterruptedException {
        JsonNode red = get("/api/red");
        comprobar(red.path("vertices").size() == 2 && red.path("aristas").size() == 1
                        && ids(get("/api/buscar?q=Mirador").path("ids"), "NOR"),
                "el segundo servidor publica y busca puntos del archivo de la red mínima");
        JsonNode ida = get("/api/ruta?origen=SUR&destino=NOR&perfil=PIE").path("resultados").path(0);
        JsonNode vuelta = get("/api/ruta?origen=NOR&destino=SUR").path("resultados").path(0);
        comprobar(ids(ida.path("tramos"), "P100") && ida.path("distanciaKm").asDouble() == 0.45
                        && !vuelta.path("encontrada").asBoolean(true),
                "la red mínima muestra un tramo de ida y respeta la falta de regreso");
    }

    /** O(B) para transferir y conservar una respuesta de B bytes, además del trabajo del servidor. */
    private HttpResponse<String> peticion(String metodo, String ruta) throws IOException, InterruptedException {
        HttpRequest solicitud = HttpRequest.newBuilder(URI.create(base + ruta)).timeout(Duration.ofSeconds(10))
                .method(metodo, HttpRequest.BodyPublishers.noBody()).build();
        return CLIENTE.send(solicitud, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    /** O(B) adicional para interpretar B bytes de JSON de una respuesta satisfactoria. */
    private JsonNode get(String ruta) throws IOException, InterruptedException {
        HttpResponse<String> respuesta = peticion("GET", ruta);
        if (respuesta.statusCode() != 200 || !esJson(respuesta)) {
            throw new AssertionError("GET " + ruta + " devolvió " + respuesta.statusCode() + ": " + respuesta.body());
        }
        return JSON.readTree(respuesta.body());
    }

    /** O(B) para leer el cuerpo de error. */
    private void error(String metodo, String ruta, int esperado) throws IOException, InterruptedException {
        HttpResponse<String> respuesta = peticion(metodo, ruta);
        comprobar(respuesta.statusCode() == esperado && esJson(respuesta)
                        && !JSON.readTree(respuesta.body()).path("error").asText("").isBlank(),
                metodo + " " + ruta + " devuelve " + esperado + " con un mensaje JSON");
    }

    /** O(1) para cabeceras de tamaño acotado. */
    private static boolean esJson(HttpResponse<?> respuesta) {
        return respuesta.headers().firstValue("Content-Type").orElse("").startsWith("application/json");
    }

    /** O(N) para encontrar el registro en una lista de N objetos con IDs breves. */
    private static JsonNode porId(JsonNode lista, String id) {
        for (JsonNode nodo : lista) {
            if (id.equals(nodo.path("id").asText())) return nodo;
        }
        throw new AssertionError("Falta el registro " + id);
    }

    /** O(K) para cotejar K identificadores breves en el orden esperado. */
    private static boolean ids(JsonNode recibido, String... esperados) {
        return recibido.equals(JSON.valueToTree(List.of(esperados)));
    }

    /** O(1) para los mensajes de la suite. */
    private static void comprobar(boolean condicion, String caso) {
        if (!condicion) throw new AssertionError(caso);
        aprobadas++;
        System.out.println("OK  " + caso);
    }
}
