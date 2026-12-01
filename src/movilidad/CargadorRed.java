package movilidad;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Lee una red completa antes de ponerla a disposición del programa. */
public final class CargadorRed {
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    /** O(1). Agrupa el nombre de la red y el grafo cargado. Constructor y accesores O(1). */
    public record Red(String nombre, Grafo grafo) { }

    /** O(1). Todos los métodos de lectura son estáticos. */
    private CargadorRed() { }

    /** B bytes, V puntos, E conexiones: O(B + V + E) esperado en tiempo y espacio. */
    public static Red cargar(Path archivo) throws IOException {
        JsonNode raiz;
        try (InputStream entrada = Files.newInputStream(archivo)) {
            raiz = JSON.readTree(entrada);
        }
        if (raiz == null || !raiz.isObject()) {
            throw new IllegalArgumentException("La red debe ser un objeto JSON.");
        }
        String nombre = texto(raiz, "nombre");
        Grafo grafo = new Grafo();
        int posicion = 0;
        for (JsonNode punto : arreglo(raiz, "vertices")) {
            try {
                grafo.agregarVertice(new Vertice(texto(punto, "id"), texto(punto, "nombre"),
                        numero(punto, "latitud"), numero(punto, "longitud")));
            } catch (IllegalArgumentException error) {
                throw new IllegalArgumentException("vertices[" + posicion + "]: " + error.getMessage(), error);
            }
            posicion++;
        }
        posicion = 0;
        for (JsonNode tramo : arreglo(raiz, "aristas")) {
            try {
                grafo.agregarLado(leerLado(tramo, grafo));
            } catch (IllegalArgumentException error) {
                throw new IllegalArgumentException("aristas[" + posicion + "]: " + error.getMessage(), error);
            }
            posicion++;
        }
        return new Red(nombre, grafo);
    }

    /** O(1) esperado para campos e identificadores de longitud acotada. */
    private static Lado leerLado(JsonNode tramo, Grafo grafo) {
        String id = texto(tramo, "id");
        Vertice origen = extremo(tramo, "origen", grafo);
        Vertice destino = extremo(tramo, "destino", grafo);
        String nombreModo = texto(tramo, "modo");
        Modo modo;
        try {
            modo = Modo.valueOf(nombreModo);
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("Modo desconocido en " + id + ": " + nombreModo, error);
        }
        JsonNode valorLinea = tramo.get("linea");
        if (valorLinea == null) {
            throw new IllegalArgumentException("Falta el campo linea en " + id + ".");
        }
        String linea = valorLinea.isNull() ? null : texto(tramo, "linea");
        if (!tramo.path("abierta").isBoolean()) {
            throw new IllegalArgumentException("abierta debe ser true o false en " + id + ".");
        }
        return new Lado(id, origen, destino, modo, linea, numero(tramo, "distanciaKm"),
                numero(tramo, "tiempoBaseMin"), numero(tramo, "costo"),
                numero(tramo, "factorTrafico"), tramo.get("abierta").booleanValue());
    }

    /** O(1) esperado con identificadores de longitud acotada. */
    private static Vertice extremo(JsonNode tramo, String campo, Grafo grafo) {
        String id = texto(tramo, campo);
        Vertice punto = grafo.buscarVertice(id);
        if (punto == null) {
            throw new IllegalArgumentException("El campo " + campo + " apunta a un vértice inexistente: " + id);
        }
        return punto;
    }

    /** O(1) esperado. Devuelve el arreglo completo sin copiarlo. */
    private static JsonNode arreglo(JsonNode objeto, String campo) {
        JsonNode valor = objeto.path(campo);
        if (!valor.isArray()) {
            throw new IllegalArgumentException(campo + " debe ser una lista JSON.");
        }
        return valor;
    }

    /** O(L) en el peor caso por comprobar que el texto de longitud L tenga contenido. */
    private static String texto(JsonNode objeto, String campo) {
        JsonNode valor = objeto.path(campo);
        if (!valor.isTextual() || valor.textValue().isBlank()) {
            throw new IllegalArgumentException(campo + " debe ser texto con contenido.");
        }
        return valor.textValue();
    }

    /** O(1) esperado para campos y números de tamaño acotado. */
    private static double numero(JsonNode objeto, String campo) {
        JsonNode valor = objeto.path(campo);
        if (!valor.isNumber()) {
            throw new IllegalArgumentException(campo + " debe ser un número JSON.");
        }
        return valor.doubleValue();
    }
}
