package movilidad;

/** Ubicación de la red. La etiqueta y los dos grados provienen del ejercicio de grafos. */
public final class Vertice {
    private final String etiqueta;
    private final String nombre;
    private final double latitud;
    private final double longitud;
    private boolean registrado;
    private volatile int gradoInt;
    private volatile int gradoExt;

    /** O(|id| + |nombre|) en tiempo para validar los textos. */
    public Vertice(String id, String nombre, double latitud, double longitud) {
        if (id == null || id.isBlank() || nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("La ubicación necesita un ID y un nombre.");
        }
        if (!Double.isFinite(latitud) || latitud < -90 || latitud > 90
                || !Double.isFinite(longitud) || longitud < -180 || longitud > 180) {
            throw new IllegalArgumentException("Coordenadas fuera de rango para " + id);
        }
        this.etiqueta = id;
        this.nombre = nombre;
        this.latitud = latitud;
        this.longitud = longitud;
    }

    /** O(1). Devuelve el ID estable que se usa en los archivos. */
    public String obtEtiqueta() { return etiqueta; }

    /** O(1). */
    public String nombre() { return nombre; }

    /** O(1). */
    public double latitud() { return latitud; }

    /** O(1). */
    public double longitud() { return longitud; }

    /** O(1). Cuenta todas las conexiones que llegan, incluidas las cerradas. */
    public int obtGradoInt() { return gradoInt; }

    /** O(1). Cuenta todas las conexiones que salen, incluidas las cerradas. */
    public int obtGradoExt() { return gradoExt; }

    /** O(1). Cada objeto pertenece a un solo grafo porque mantiene sus propios grados. */
    synchronized void registrarEnGrafo() {
        if (registrado) {
            throw new IllegalArgumentException("La ubicación ya pertenece a un grafo: " + etiqueta);
        }
        registrado = true;
    }

    /** O(1). El grafo propietario registra una llegada. */
    void incGradoInt() { gradoInt++; }

    /** O(1). El grafo propietario registra una salida. */
    void incGradoExt() { gradoExt++; }
}
