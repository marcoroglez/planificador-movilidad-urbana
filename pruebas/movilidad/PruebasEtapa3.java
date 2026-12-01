package movilidad;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import movilidad.PlanificadorRutas.Algoritmo;
import movilidad.PlanificadorRutas.Criterio;
import movilidad.PlanificadorRutas.Perfil;
import movilidad.PlanificadorRutas.Resultado;

/** Prueba pesos conocidos a mano y luego compara todos los viajes de la muestra. */
public final class PruebasEtapa3 {
    private static int aprobadas;

    /** O(1). La suite se ejecuta mediante main. */
    private PruebasEtapa3() { }

    /** Domina compararPares: O(V²·P·C·R), con P perfiles, C criterios y R costo de una consulta. */
    public static void main(String[] args) throws IOException {
        aprobadas = 0;
        Grafo ciudad = CargadorRed.cargar(Path.of("datos", "cdmx.json")).grafo();
        PlanificadorRutas rutas = new PlanificadorRutas(ciudad);
        for (Algoritmo algoritmo : Algoritmo.values()) {
            casosCdmx(rutas, algoritmo);
            atajosYPendientes(algoritmo);
        }
        compararPares(ciudad, rutas);
        transbordos(ciudad);
        System.out.println("Total de comprobaciones de la etapa 3: " + aprobadas);
    }

    /** O(R) para un número fijo de consultas de distancia y tiempo. */
    private static void casosCdmx(PlanificadorRutas rutas, Algoritmo algoritmo) {
        String prefijo = algoritmo + " ";
        Resultado corta = rutas.calcular("BEL", "HID", Criterio.DISTANCIA, algoritmo, Perfil.PUBLICO);
        rutaEsperada(prefijo + "transporte con caminata minimiza kilómetros", corta, 0.9, 12, 0, "P01");
        Resultado rapida = rutas.calcular("BEL", "HID", Criterio.TIEMPO, algoritmo, Perfil.PUBLICO);
        rutaEsperada(prefijo + "transporte con caminata minimiza minutos", rapida, 1, 4, 5, "T01");
        Resultado auto = rutas.calcular("BEL", "HID", Criterio.TIEMPO, algoritmo, Perfil.AUTOMOVIL);
        rutaEsperada(prefijo + "automóvil usa los minutos con tráfico", auto, 1.1, 4.5, 3, "A01");
        Resultado caminata = rutas.calcular("BEL", "HID", Criterio.TIEMPO, algoritmo, Perfil.PIE);
        rutaEsperada(prefijo + "a pie excluye vehículos", caminata, 0.9, 12, 0, "P01");
        Resultado cerrado = rutas.calcular("REV", "HID", Criterio.DISTANCIA, algoritmo, Perfil.AUTOMOVIL);
        comprobar(!cerrado.encontrada() && cerrado.tramos().isEmpty(), prefijo + "respeta el cierre A03");
        Resultado identidad = rutas.calcular("AIS", "AIS", Criterio.TIEMPO, algoritmo, Perfil.PUBLICO);
        rutaEsperada(prefijo + "una parada aislada llega a sí misma", identidad, 0, 0, 0);
        rechazar(prefijo + "rechaza un origen inexistente",
                () -> rutas.calcular("X", "BEL", Criterio.DISTANCIA, algoritmo, Perfil.PIE));
        rechazar(prefijo + "rechaza un destino inexistente",
                () -> rutas.calcular("BEL", "X", Criterio.TIEMPO, algoritmo, Perfil.PUBLICO));
    }

    /** O(1) para este grafo fijo. Los kilómetros y minutos se eligen para trazar las sumas a mano. */
    private static void atajosYPendientes(Algoritmo algoritmo) {
        Grafo grafo = new Grafo();
        Vertice s = punto(grafo, "S", 0);
        Vertice t = punto(grafo, "T", 0.001);
        Vertice x = punto(grafo, "X", 40);
        Vertice y = punto(grafo, "Y", 42);
        punto(grafo, "AIS", 11);
        tramo(grafo, "directo", s, t, 8);
        tramo(grafo, "caro", s, x, 7);
        tramo(grafo, "primero", s, y, 1);
        tramo(grafo, "mejora", y, x, 1);
        tramo(grafo, "ultimo", x, t, 1);
        tramo(grafo, "regreso", x, y, 1);
        tramo(grafo, "lazo", y, y, 0);
        PlanificadorRutas rutas = new PlanificadorRutas(grafo);
        for (Criterio criterio : Criterio.values()) {
            Resultado atajo = rutas.calcular("S", "T", criterio, algoritmo, Perfil.PIE);
            rutaEsperada(algoritmo + " " + criterio + " encuentra el atajo lejano de peso tres",
                    atajo, 3, 3, 0, "primero", "mejora", "ultimo");
        }
        Resultado agotada = rutas.calcular("S", "AIS", Criterio.TIEMPO, algoritmo, Perfil.PIE);
        comprobar(!agotada.encontrada() && agotada.expandidos() == 4 && agotada.evaluadas() == 7,
                algoritmo + " agota la cola y descarta las propuestas obsoletas sin reexpandir");
        tramo(grafo, "gratis", y, t, 0);
        Resultado cero = rutas.calcular("Y", "T", Criterio.DISTANCIA, algoritmo, Perfil.PIE);
        rutaEsperada(algoritmo + " admite peso cero entre puntos distintos", cero, 0, 0, 0, "gratis");
    }

    /** O(V²·P·C·R) con R igual al costo de búsqueda, incluida la reconstrucción de la ruta. */
    private static void compararPares(Grafo grafo, PlanificadorRutas rutas) {
        List<Vertice> puntos = grafo.vertices();
        int viajesComparados = 0;
        for (Perfil perfil : Perfil.values()) {
            for (Criterio criterio : Criterio.values()) {
                for (Vertice origen : puntos) {
                    for (Vertice destino : puntos) {
                        String desde = origen.obtEtiqueta();
                        String hasta = destino.obtEtiqueta();
                        Resultado d = rutas.calcular(desde, hasta, criterio, Algoritmo.DIJKSTRA, perfil);
                        Resultado a = rutas.calcular(desde, hasta, criterio, Algoritmo.ASTAR, perfil);
                        double pesoD = criterio == Criterio.DISTANCIA ? d.distanciaKm() : d.tiempoMin();
                        double pesoA = criterio == Criterio.DISTANCIA ? a.distanciaKm() : a.tiempoMin();
                        if (d.encontrada() != a.encontrada() || !cerca(pesoD, pesoA)
                                || !itinerarioValido(d, origen, destino, perfil)
                                || !itinerarioValido(a, origen, destino, perfil)) {
                            throw new AssertionError("Revisar " + desde + " -> " + hasta + " " + perfil + " " + criterio);
                        }
                        viajesComparados++;
                    }
                }
                comprobar(true, perfil + " " + criterio + " coincide en los " + puntos.size() * puntos.size()
                        + " pares y ambas rutas respetan sus tramos");
            }
        }
        System.out.println("Viajes contrastados en CDMX: " + viajesComparados
                + " (" + viajesComparados * 2 + " ejecuciones individuales)");
    }

    /** Costo de un número fijo de búsquedas por punto y última línea. */
    private static void transbordos(Grafo ciudad) {
        RutasTransbordos publicas = new RutasTransbordos(ciudad);
        Resultado rapida = new PlanificadorRutas(ciudad).calcular("ZOC", "BAL", Criterio.TIEMPO,
                Algoritmo.DIJKSTRA, Perfil.PUBLICO);
        rutaEsperada("Zócalo a Balderas tarda 12.5 minutos cambiando de Centro a Alameda",
                rapida, 2.7, 12.5, 10, "T03", "T05");
        RutasTransbordos.Resultado sinCambio = publicas.calcular("ZOC", "BAL");
        comprobar(sinCambio.transbordos() == 0, "la caminata antes de la primera subida permite cero cambios");
        rutaEsperada("Zócalo a Balderas minimiza cambios y desempata por los minutos reales",
                sinCambio.ruta(), 2.6, 22.5, 5, "P03", "T05");
        comprobar(!publicas.calcular("REV", "HID").ruta().encontrada(),
                "minimizar transbordos también puede devolver destino inalcanzable");

        Grafo grafo = new Grafo();
        Vertice a = punto(grafo, "A", 0);
        Vertice r = punto(grafo, "R", 1);
        Vertice m = punto(grafo, "M", 2);
        Vertice q = punto(grafo, "Q", 3);
        Vertice t = punto(grafo, "T", 4);
        servicio(grafo, "rojo", a, m, "Roja", 1);
        servicio(grafo, "azul", a, m, "Azul", 3);
        servicio(grafo, "soloRojo", r, m, "Roja", 2);
        tramo(grafo, "andar", m, q, 1);
        servicio(grafo, "continuar", q, t, "Azul", 1);
        RutasTransbordos intercambios = new RutasTransbordos(grafo);
        RutasTransbordos.Resultado mismaLinea = intercambios.calcular("A", "T");
        comprobar(mismaLinea.transbordos() == 0, "caminar y retomar la misma línea conserva cero cambios");
        rutaEsperada("conservar la llegada por Azul a M evita un cambio posterior",
                mismaLinea.ruta(), 3, 5, 0, "azul", "andar", "continuar");
        comprobar(intercambios.calcular("R", "T").transbordos() == 1,
                "caminar entre dos líneas distintas cuenta un cambio");
        RutasTransbordos.Resultado aPie = intercambios.calcular("M", "Q");
        comprobar(aPie.transbordos() == 0 && aPie.ruta().encontrada() && cerca(aPie.ruta().tiempoMin(), 1),
                "un viaje a pie llega a su destino sin transbordos");
    }

    /** O(K) para K tramos. Verifica dirección, aperturas y totales sin ejecutar la búsqueda. */
    private static boolean itinerarioValido(Resultado ruta, Vertice origen, Vertice destino, Perfil perfil) {
        if (!ruta.encontrada()) {
            return ruta.tramos().isEmpty();
        }
        Vertice actual = origen;
        double km = 0;
        double min = 0;
        double costo = 0;
        for (Lado tramo : ruta.tramos()) {
            if (tramo.obtVInicial() != actual || !tramo.abierta() || !perfil.admite(tramo.modo())) {
                return false;
            }
            actual = tramo.obtVTerminal();
            km += tramo.distanciaKm();
            min += tramo.tiempoActualMin();
            costo += tramo.costo();
        }
        return actual == destino && cerca(km, ruta.distanciaKm()) && cerca(min, ruta.tiempoMin())
                && cerca(costo, ruta.costo());
    }

    /** O(1) esperado para las etiquetas breves de la suite. */
    private static Vertice punto(Grafo grafo, String id, double longitud) {
        Vertice vertice = new Vertice(id, id, 0, longitud);
        grafo.agregarVertice(vertice);
        return vertice;
    }

    /** O(1) amortizado esperado con los IDs de la muestra. */
    private static void tramo(Grafo grafo, String id, Vertice origen, Vertice destino, double peso) {
        grafo.agregarLado(new Lado(id, origen, destino, Modo.PIE, null, peso, peso, 0, 1, true));
    }

    /** O(1) amortizado esperado con nombres cortos. Cada servicio mide 1 km. */
    private static void servicio(Grafo grafo, String id, Vertice origen, Vertice destino,
                                 String linea, double minutos) {
        grafo.agregarLado(new Lado(id, origen, destino, Modo.TRANSPORTE, linea, 1, minutos, 0, 1, true));
    }

    /** O(K) para comparar las K aristas de la ruta y los totales conocidos. */
    private static void rutaEsperada(String caso, Resultado ruta, double km, double min, double costo,
                                     String... ids) {
        List<String> tramos = ruta.tramos().stream().map(Lado::id).toList();
        comprobar(ruta.encontrada() && tramos.equals(List.of(ids)) && cerca(km, ruta.distanciaKm())
                && cerca(min, ruta.tiempoMin()) && cerca(costo, ruta.costo()), caso);
    }

    /** O(1). Tolerancia relativa para las operaciones decimales de las muestras. */
    private static boolean cerca(double x, double y) {
        return Math.abs(x - y) <= 1e-9 * Math.max(1, Math.max(Math.abs(x), Math.abs(y)));
    }

    /** O(1) para un mensaje de tamaño acotado. */
    private static void comprobar(boolean condicion, String caso) {
        if (!condicion) throw new AssertionError(caso);
        aprobadas++;
        System.out.println("OK  " + caso);
    }

    /** Costo de la consulta que debe rechazarse más O(1) para comprobar el tipo de error. */
    private static void rechazar(String caso, Runnable consulta) {
        try {
            consulta.run();
        } catch (IllegalArgumentException esperada) {
            comprobar(true, caso);
            return;
        }
        throw new AssertionError(caso + ": se esperaba IllegalArgumentException");
    }
}
