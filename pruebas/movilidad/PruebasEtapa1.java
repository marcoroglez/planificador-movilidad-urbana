package movilidad;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;

/** Comprobaciones del modelo y del lector ejecutables con ejecutar.ps1 -Pruebas. */
public class PruebasEtapa1 {
    private static int aprobadas;

    private static final String PUNTO_A =
            "{\"id\":\"A\",\"nombre\":\"Origen\",\"latitud\":19.43,\"longitud\":-99.13}";
    private static final String PUNTO_B =
            "{\"id\":\"B\",\"nombre\":\"Destino\",\"latitud\":19.431,\"longitud\":-99.13}";
    private static final String TRAMO = """
            {"id":"AB","origen":"A","destino":"B","modo":"PIE","linea":null,
             "distanciaKm":0.2,"tiempoBaseMin":3,"costo":0,"factorTrafico":1,"abierta":true}
            """;

    // O(1). La suite se inicia solo mediante main.
    private PruebasEtapa1() { }

    // Las redes de prueba son fijas. Para B bytes de entrada y tablas hash, tiempo esperado O(B).
    public static void main(String[] args) throws IOException {
        CargadorRed.Red cdmx = CargadorRed.cargar(Path.of("datos", "cdmx.json"));
        CargadorRed.Red minima = CargadorRed.cargar(Path.of("datos", "red-minima.json"));
        ejemplos(cdmx, minima);
        entradasInvalidas();
        System.out.println("Total de comprobaciones aprobadas: " + aprobadas);
    }

    // O(V + E) si se generaliza la muestra; se consultan las listas y las salidas de BEL.
    private static void ejemplos(CargadorRed.Red ciudad, CargadorRed.Red pequena) {
        Grafo red = ciudad.grafo();
        Grafo otra = pequena.grafo();
        comprobar(ciudad.nombre().equals("CDMX mixta (red simulada)")
                        && red.vertices().size() == 6 && red.lados().size() == 12,
                "CDMX carga los 6 puntos y las 12 conexiones del archivo");
        comprobar(pequena.nombre().equals("Paseo del lago (red simulada)")
                        && otra.vertices().size() == 2 && otra.lados().size() == 1
                        && otra.buscarVertice("BEL") == null && red.buscarVertice("SUR") == null,
                "el mismo cargador admite otra red sin mezclar sus datos");

        Lado ida = otra.buscarLado("P100");
        comprobar(ida.obtVInicial() == otra.buscarVertice("SUR")
                        && ida.obtVTerminal() == otra.buscarVertice("NOR")
                        && otra.salidas("SUR").contains(ida) && otra.salidas("NOR").isEmpty(),
                "SUR tiene camino directo a NOR y NOR carece de salida de regreso");

        Vertice bellasArtes = red.buscarVertice("BEL");
        Vertice hidalgo = red.buscarVertice("HID");
        Set<Modo> modos = EnumSet.noneOf(Modo.class);
        int paralelas = 0;
        for (Lado lado : red.salidas("BEL")) {
            if (lado.obtVTerminal() == hidalgo) {
                modos.add(lado.modo());
                paralelas++;
            }
        }
        comprobar(paralelas == 3 && modos.equals(EnumSet.of(Modo.PIE, Modo.TRANSPORTE, Modo.AUTOMOVIL)),
                "BEL a HID conserva tres conexiones independientes, una por modo");
        comprobar(bellasArtes.obtGradoInt() == 3 && bellasArtes.obtGradoExt() == 4,
                "los grados de BEL cuentan por separado los tramos paralelos");
        Vertice aislada = red.buscarVertice("AIS");
        comprobar(aislada.obtGradoInt() == 0 && aislada.obtGradoExt() == 0,
                "una parada sin conexiones se conserva al cargar el archivo");
        Lado auto = red.buscarLado("A01");
        comprobar(auto.tiempoBaseMin() == 3 && auto.factorTrafico() == 1.5
                        && auto.tiempoActualMin() == 4.5 && auto.distanciaKm() == 1.1,
                "el tráfico multiplica los minutos del automóvil y conserva los kilómetros");
        comprobar(red.buscarLado("P01").linea() == null && auto.linea() == null
                        && "Centro".equals(red.buscarLado("T01").linea())
                        && "Alameda".equals(red.buscarLado("T04").linea()),
                "cada transporte conserva su línea; caminata y automóvil carecen de línea");
        comprobar(!red.buscarLado("A03").abierta() && red.buscarVertice("REV").obtGradoExt() == 1,
                "una conexión cerrada sigue formando parte de la estructura del grafo");
    }

    // Para archivos de B bytes, cada caso cuesta O(B) esperado; la cantidad de casos es fija.
    private static void entradasInvalidas() throws IOException {
        String puntos = PUNTO_A + "," + PUNTO_B;
        Path temporal = Files.createTempFile("movilidad-etapa1-", ".json");
        try {
            rechazar(temporal, red(PUNTO_A + "," + PUNTO_A, ""), IllegalArgumentException.class,
                    "se rechazan identificadores de vértice duplicados");
            rechazar(temporal, red(puntos, TRAMO + "," + TRAMO), IllegalArgumentException.class,
                    "se rechazan identificadores de conexión duplicados");
            rechazar(temporal, red(PUNTO_A, TRAMO), IllegalArgumentException.class,
                    "se rechaza un tramo cuyo destino B no existe");
            rechazar(temporal, red(puntos, TRAMO.replace("\"distanciaKm\":0.2", "\"distanciaKm\":-1")),
                    IllegalArgumentException.class, "se rechaza una distancia negativa");
            rechazar(temporal, red(puntos, TRAMO.replace("\"distanciaKm\":0.2", "\"distanciaKm\":\"0.2\"")),
                    IllegalArgumentException.class, "se rechaza una distancia escrita como texto");
            rechazar(temporal, red(puntos, TRAMO.replace("\"costo\":0,", "")),
                    IllegalArgumentException.class, "se rechaza un tramo sin el campo costo");
            rechazar(temporal, red(puntos, TRAMO.replace("\"factorTrafico\":1", "\"factorTrafico\":1.5")),
                    IllegalArgumentException.class, "se rechaza tráfico vehicular en una caminata");
            rechazar(temporal, red(puntos, TRAMO.replace("\"PIE\"", "\"TRANSPORTE\"")),
                    IllegalArgumentException.class, "un servicio de transporte debe tener línea");
            rechazar(temporal, red(puntos, TRAMO.replace("\"PIE\"", "\"BICICLETA\"")),
                    IllegalArgumentException.class, "se rechaza un modo fuera de los tres acordados");
            rechazar(temporal, "{", IOException.class, "se identifica un documento JSON truncado");
        } finally {
            Files.deleteIfExists(temporal);
        }
    }

    // O(B) para construir el texto de B caracteres.
    private static String red(String puntos, String tramos) {
        return "{\"nombre\":\"Prueba\",\"vertices\":[" + puntos + "],\"aristas\":[" + tramos + "]}";
    }

    // O(B) esperado al escribir y cargar B bytes de una red con identificadores breves.
    private static void rechazar(Path archivo, String json, Class<? extends Exception> tipo,
                                 String descripcion) throws IOException {
        Files.writeString(archivo, json, StandardCharsets.UTF_8);
        try {
            CargadorRed.cargar(archivo);
        } catch (IOException | IllegalArgumentException error) {
            if (!tipo.isInstance(error)) {
                throw new AssertionError(descripcion + ". Tipo de error inesperado", error);
            }
            comprobar(true, descripcion);
            return;
        }
        throw new AssertionError(descripcion + ". Se aceptó una red inválida");
    }

    // O(1) para los mensajes fijos de esta suite.
    private static void comprobar(boolean condicion, String descripcion) {
        if (!condicion) {
            throw new AssertionError(descripcion);
        }
        aprobadas++;
        System.out.println("OK  " + descripcion);
    }
}
