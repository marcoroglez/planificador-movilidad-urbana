package movilidad;

import java.util.Locale;
import movilidad.PlanificadorRutas.Algoritmo;
import movilidad.PlanificadorRutas.Criterio;
import movilidad.PlanificadorRutas.Perfil;
import movilidad.PlanificadorRutas.Resultado;

/** Traduce las opciones de la terminal e imprime los tramos y el trabajo de los algoritmos. */
final class SalidaRutas {
    /** O(1). Se usa desde Main. */
    private SalidaRutas() { }

    /** Una o dos búsquedas en el mismo grafo, más el tiempo de imprimir sus itinerarios. */
    static void mostrar(Grafo grafo, String origen, String destino, String criterioElegido,
                        String algoritmoElegido, String perfilElegido) {
        String criterio = opcion(criterioElegido, "DISTANCIA");
        String algoritmo = opcion(algoritmoElegido, criterio.equals("TRANSBORDOS") ? "DIJKSTRA" : "COMPARAR");
        Perfil perfil = switch (opcion(perfilElegido, "PUBLICO")) {
            case "PUBLICO" -> Perfil.PUBLICO;
            case "PIE" -> Perfil.PIE;
            case "AUTOMOVIL" -> Perfil.AUTOMOVIL;
            default -> throw new IllegalArgumentException("Elige un perfil: PUBLICO, PIE o AUTOMOVIL.");
        };

        System.out.printf("Viaje %s -> %s | criterio: %s | perfil: %s%n", origen, destino, criterio, perfil);
        if (criterio.equals("TRANSBORDOS")) {
            if (perfil != Perfil.PUBLICO || !algoritmo.equals("DIJKSTRA")) {
                throw new IllegalArgumentException("TRANSBORDOS usa el perfil PUBLICO y Dijkstra por estación y línea.");
            }
            RutasTransbordos motor = new RutasTransbordos(grafo);
            long inicio = System.nanoTime();
            RutasTransbordos.Resultado resultado = motor.calcular(origen, destino);
            imprimir("Menos transbordos", resultado.ruta(), System.nanoTime() - inicio);
            if (resultado.ruta().encontrada()) {
                System.out.println("Cambios de línea: " + resultado.transbordos());
            }
            return;
        }

        Criterio peso = switch (criterio) {
            case "DISTANCIA" -> Criterio.DISTANCIA;
            case "TIEMPO" -> Criterio.TIEMPO;
            default -> throw new IllegalArgumentException("Elige un criterio: DISTANCIA, TIEMPO o TRANSBORDOS.");
        };
        PlanificadorRutas motor = new PlanificadorRutas(grafo);
        switch (algoritmo) {
            case "DIJKSTRA" -> ejecutar(motor, origen, destino, peso, Algoritmo.DIJKSTRA, perfil);
            case "ASTAR", "A*" -> ejecutar(motor, origen, destino, peso, Algoritmo.ASTAR, perfil);
            case "COMPARAR" -> {
                Resultado dijkstra = ejecutar(motor, origen, destino, peso, Algoritmo.DIJKSTRA, perfil);
                Resultado aEstrella = ejecutar(motor, origen, destino, peso, Algoritmo.ASTAR, perfil);
                comparar(dijkstra, aEstrella, peso);
            }
            default -> throw new IllegalArgumentException("Elige un algoritmo: DIJKSTRA, ASTAR o COMPARAR.");
        }
    }

    /** O(L) en tiempo y espacio sobre la longitud L de la opción. */
    private static String opcion(String valor, String predeterminado) {
        return valor == null ? predeterminado : valor.strip().toUpperCase(Locale.ROOT);
    }

    /** Costo de calcular la ruta más su impresión. Solo se cronometra calcular(). */
    private static Resultado ejecutar(PlanificadorRutas motor, String origen, String destino,
                                     Criterio peso, Algoritmo algoritmo, Perfil perfil) {
        long inicio = System.nanoTime();
        Resultado resultado = motor.calcular(origen, destino, peso, algoritmo, perfil);
        imprimir(algoritmo == Algoritmo.DIJKSTRA ? "Dijkstra" : "A*", resultado, System.nanoTime() - inicio);
        return resultado;
    }

    /** O(K + C) en tiempo para K tramos y C caracteres de salida. */
    private static void imprimir(String titulo, Resultado resultado, long nanos) {
        System.out.println(titulo);
        if (resultado.encontrada()) {
            if (resultado.tramos().isEmpty()) {
                System.out.println("  Origen y destino coinciden. El viaje tiene cero tramos.");
            }
            for (Lado lado : resultado.tramos()) {
                String servicio = lado.linea() == null ? lado.modo().name() : "Línea " + lado.linea();
                System.out.printf(Locale.ROOT, "  %s | %s -> %s | %s | %.2f km | %.2f min%n",
                        lado.id(), lado.obtVInicial().nombre(), lado.obtVTerminal().nombre(),
                        servicio, lado.distanciaKm(), lado.tiempoActualMin());
            }
            System.out.printf(Locale.ROOT, "  Total: %.2f km | %.2f min | %.2f MXN%n",
                    resultado.distanciaKm(), resultado.tiempoMin(), resultado.costo());
        } else {
            System.out.println("  Sin ruta con las conexiones abiertas de este perfil.");
        }
        System.out.printf(Locale.ROOT,
                "  Estados expandidos: %d | tramos evaluados en la búsqueda: %d | cálculo: %.3f ms%n",
                resultado.expandidos(), resultado.evaluadas(), nanos / 1_000_000.0);
    }

    /** O(1). Compara únicamente el criterio optimizado, incluidos resultados sin ruta. */
    private static void comparar(Resultado primero, Resultado segundo, Criterio criterio) {
        if (!primero.encontrada() && !segundo.encontrada()) {
            System.out.println("Comparación: ambos coinciden en que no hay ruta.");
            return;
        }
        double a = criterio == Criterio.DISTANCIA ? primero.distanciaKm() : primero.tiempoMin();
        double b = criterio == Criterio.DISTANCIA ? segundo.distanciaKm() : segundo.tiempoMin();
        double tolerancia = 1e-9 * Math.max(1, Math.max(a, b));
        if (primero.encontrada() != segundo.encontrada() || Math.abs(a - b) > tolerancia) {
            throw new IllegalStateException("Los algoritmos difieren en el resultado de esta consulta.");
        }
        System.out.println("Comparación: ambos coinciden en el peso óptimo.");
    }
}
