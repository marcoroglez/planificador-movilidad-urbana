package movilidad;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/** Comprueba que la edición y las consultas HTTP comparten la misma versión de la red. */
public final class PruebasWebDinamica {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String VIAJE = "/api/ruta?origen=BEL&destino=HID&criterio=TIEMPO";
    private final HttpClient cliente = HttpClient.newHttpClient();
    private final String base;
    private int aprobadas;

    /** O(1). Windows proporciona un puerto libre para esta ejecución. */
    private PruebasWebDinamica(HttpServer servidor) {
        base = "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    /** Una carga de la muestra y un número fijo de modificaciones y búsquedas. */
    public static void main(String[] args) throws Exception {
        CargadorRed.Red red = CargadorRed.cargar(Path.of("datos", "cdmx.json"));
        HttpServer servidor = ServidorWeb.iniciar(red, 0, Path.of("web"));
        try {
            PruebasWebDinamica suite = new PruebasWebDinamica(servidor);
            suite.cierresYReaperturas();
            suite.relojYRestablecimiento();
            suite.alternativasYErrores();
            System.out.println("Total de comprobaciones web dinámicas: " + suite.aprobadas);
        } finally {
            servidor.stop(0);
        }
    }

    /** Costo de consultar y editar una cantidad fija de conexiones y calcular sus alternativas. */
    private void cierresYReaperturas() throws Exception {
        JsonNode estado = get("/api/estado");
        verificar(estado.path("version").asLong(-1) == 0 && estado.path("paso").asLong(-1) == 0
                && !estado.path("automatico").asBoolean(true) && estado.path("intervaloSegundos").asInt() == 10,
                "un servidor nuevo presenta la simulación pausada en el paso cero con intervalos de diez segundos");
        JsonNode inicial = get(VIAJE);
        verificar(ambosConTramo(inicial, "T01", 4) && inicial.path("version").equals(estado.path("version")),
                "Dijkstra y A* eligen T01 antes de editar la red");
        JsonNode cierre = post("/api/tramo", "{\"id\":\"T01\",\"abierta\":false}");
        JsonNode desvio = get(VIAJE);
        verificar(cierre.path("version").asLong() > estado.path("version").asLong()
                && desvio.path("version").equals(cierre.path("version")) && ambosConTramo(desvio, "P01", 12)
                && desvio.at("/resultados/0/alternativas").isEmpty(),
                "cerrar T01 publica una nueva versión y deja únicamente la caminata P01");
        JsonNode cierrePeatonal = post("/api/tramo", "{\"id\":\"P01\",\"abierta\":false}");
        JsonNode sinRuta = get(VIAJE);
        verificar(cierrePeatonal.path("version").equals(sinRuta.path("version"))
                && sinRuta.path("coinciden").asBoolean() && !sinRuta.at("/resultados/0/encontrada").asBoolean(true)
                && sinRuta.at("/resultados/0/tramos").isEmpty() && sinRuta.at("/resultados/0/alternativas").isEmpty(),
                "sin T01 ni P01 desaparecen la ruta pública y sus alternativas");
        verificar(get("/api/conectividad?origen=BEL").path("version").equals(sinRuta.path("version"))
                && get("/api/red").path("version").equals(sinRuta.path("version")),
                "conectividad, red y ruta consultadas en pausa publican la misma versión");
        post("/api/tramo", "{\"id\":\"P01\",\"abierta\":true}");
        post("/api/tramo", "{\"id\":\"T01\",\"abierta\":true}");
        verificar(ambosConTramo(get(VIAJE), "T01", 4), "reabrir T01 vuelve a mejorar el viaje por P01");
        post("/api/tramo", "{\"id\":\"T01\",\"tiempoMin\":15}");
        JsonNode editada = get(VIAJE);
        verificar(ambosConTramo(editada, "P01", 12)
                && editada.at("/resultados/0/alternativas/0/tiempoMin").asDouble() == 15,
                "editar los minutos de T01 cambia la recomendación y los minutos de la alternativa");
    }

    /** Secuencia fija de órdenes. El avance se solicita manualmente sin depender del reloj de pared. */
    private void relojYRestablecimiento() throws Exception {
        JsonNode encendido = post("/api/simulacion", "{\"accion\":\"automatico\"}");
        JsonNode pausa = post("/api/simulacion", "{\"accion\":\"pausar\"}");
        verificar(encendido.path("automatico").asBoolean() && !pausa.path("automatico").asBoolean(true)
                && pausa.path("version").asLong() > encendido.path("version").asLong(),
                "el mismo servidor permite iniciar y pausar el modo automático");
        JsonNode avance = post("/api/simulacion", "{\"accion\":\"avanzar\"}");
        verificar(avance.path("paso").asLong() == pausa.path("paso").asLong() + 1
                && !avance.path("automatico").asBoolean(true)
                && get("/api/estado").path("version").equals(avance.path("version")),
                "un paso manual en pausa publica una sola actualización");
        JsonNode restaurada = post("/api/simulacion", "{\"accion\":\"restablecer\"}");
        verificar(restaurada.path("paso").asLong(-1) == 0 && !restaurada.path("automatico").asBoolean(true)
                && restaurada.path("version").asLong() > avance.path("version").asLong()
                && ambosConTramo(get(VIAJE), "T01", 4),
                "restablecer recupera el tiempo inicial de T01 y mantiene la versión creciente");
    }

    /** Para la muestra fija valida dos desvíos por conexión y el rechazo atómico de dos ediciones. */
    private void alternativasYErrores() throws Exception {
        JsonNode viaje = get("/api/ruta?origen=ZOC&destino=BAL&criterio=TIEMPO");
        JsonNode primera = viaje.at("/resultados/0");
        JsonNode opciones = primera.path("alternativas");
        verificar(opciones.size() == 2 && ids(primera.path("tramos"), "T03", "T05")
                && ids(opciones.at("/0/tramos"), "T03", "T01", "T04")
                && ids(opciones.at("/1/tramos"), "P03", "T05")
                && opciones.at("/0/tiempoMin").asDouble() == 16
                && opciones.at("/1/tiempoMin").asDouble() == 22.5
                && opciones.equals(viaje.at("/resultados/1/alternativas")),
                "ZOC–BAL presenta dos itinerarios adicionales distintos en orden de minutos para ambos algoritmos");
        JsonNode antes = get("/api/estado");
        JsonNode duplicado = peticion("/api/tramo", "{\"id\":\"T01\",\"abierta\":false,\"abierta\":true}", 400);
        JsonNode negativo = peticion("/api/tramo", "{\"id\":\"T01\",\"abierta\":false,\"tiempoMin\":-1}", 400);
        verificar(duplicado.path("error").isTextual() && negativo.path("error").isTextual()
                && antes.equals(get("/api/estado")) && ambosConTramo(get(VIAJE), "T01", 4),
                "una clave duplicada y un tiempo inválido se rechazan sin cerrar el tramo ni cambiar la versión");
    }

    /** O(K) para revisar las secuencias que devuelven ambas búsquedas, con K tramos. */
    private static boolean ambosConTramo(JsonNode viaje, String id, double minutos) {
        JsonNode resultados = viaje.path("resultados");
        if (resultados.size() != 2 || !viaje.path("coinciden").asBoolean()) return false;
        for (JsonNode resultado : resultados) {
            if (!resultado.path("encontrada").asBoolean() || !ids(resultado.path("tramos"), id)
                    || resultado.path("tiempoMin").asDouble(-1) != minutos) return false;
        }
        return true;
    }

    /** O(K) con IDs breves para comparar una secuencia de K tramos. */
    private static boolean ids(JsonNode recibidos, String... esperados) {
        return recibidos.equals(JSON.valueToTree(List.of(esperados)));
    }

    /** Costo de la operación del servidor más O(B) para leer B bytes de respuesta. */
    private JsonNode get(String ruta) throws Exception { return peticion(ruta, null, 200); }

    /** Costo de la operación del servidor más O(B) para enviar y recibir B bytes. */
    private JsonNode post(String ruta, String cuerpo) throws Exception { return peticion(ruta, cuerpo, 200); }

    /** O(B) adicional al trabajo del servidor para enviar el cuerpo y leer el JSON de respuesta. */
    private JsonNode peticion(String ruta, String cuerpo, int codigo) throws Exception {
        HttpRequest.Builder solicitud = HttpRequest.newBuilder(URI.create(base + ruta)).timeout(Duration.ofSeconds(10));
        if (cuerpo != null) solicitud.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(cuerpo));
        HttpResponse<String> respuesta = cliente.send(solicitud.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (respuesta.statusCode() != codigo) {
            throw new AssertionError(ruta + " devolvió " + respuesta.statusCode() + ": " + respuesta.body());
        }
        return JSON.readTree(respuesta.body());
    }

    /** O(1) para las descripciones fijas de esta suite. */
    private void verificar(boolean condicion, String descripcion) {
        if (!condicion) throw new AssertionError(descripcion);
        aprobadas++;
        System.out.println("OK  " + descripcion);
    }
}
