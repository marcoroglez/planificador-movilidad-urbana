# Etapa 2 del planificador de movilidad urbana

Desde Bellas Artes puedes llegar a Hidalgo, Balderas y el Monumento a la Revolución. El Zócalo queda fuera del recorrido, aunque desde el Zócalo sí puedes salir hacia Bellas Artes. La parada AIS queda aislada desde cualquier perspectiva porque carece de entradas y salidas abiertas. Esas dos observaciones responden a preguntas distintas sobre la misma red dirigida.

## Repetir la consulta en VS Code

Abre la carpeta del proyecto y elige **Terminal → Nueva terminal**. Ejecuta los comandos de uno en uno.

```powershell
.\ejecutar.cmd -Buscar "Bellas Artes"
.\ejecutar.cmd -Origen BEL
.\ejecutar.cmd -Origen ZOC
.\ejecutar.cmd -Aisladas
```

La primera consulta devuelve el identificador `BEL`. La búsqueda acepta el ID completo o parte del nombre e ignora mayúsculas, tildes y espacios exteriores. Por ejemplo, `-Buscar zocalo` encuentra `ZOC (Zócalo)`. Si más de un nombre coincide, aparecen todos en el orden del archivo. Para `-Origen`, escribe el ID tal como aparece en el resultado. Un ID desconocido genera un mensaje de error. Las listas vacías se muestran como «ninguna».

| Consulta de CDMX | Resultado por ID | Lectura del resultado |
| --- | --- | --- |
| BFS desde BEL | BEL, HID, BAL, REV | Hidalgo y Balderas están a un tramo abierto de Bellas Artes. BFS los visita antes de los puntos que requieren dos tramos. |
| DFS desde BEL | BEL, HID, REV, BAL | La exploración entra primero en la rama de Hidalgo y alcanza Revolución antes de volver a explorar Balderas. |
| Inalcanzables desde BEL | ZOC, AIS | No hay un camino dirigido abierto desde BEL a esos puntos. |
| Inalcanzables desde ZOC | AIS | Desde ZOC sí se alcanza BEL y se puede continuar el recorrido. |
| Aisladas de toda la red | AIS | AIS carece de conexiones abiertas tanto de entrada como de salida. REV tiene entradas abiertas, aunque su única salida está cerrada. |

Los nombres del recorrido aparecen en **orden de visita**. Por ejemplo, BFS imprime HID y luego BAL porque ambos están cerca del origen en número de tramos. El orden completo describe cómo se exploró la red. Para obtener el itinerario de menor tiempo o distancia se implementará la búsqueda ponderada de la etapa siguiente.

## Cómo funcionan los dos algoritmos

**BFS usa una cola.** Primero pone BEL en la cola y lo marca como visitado. Cuando extrae BEL, encuentra tres tramos paralelos hacia HID y uno hacia BAL. Al marcar cada destino en cuanto entra en la cola, HID entra una sola vez. Al procesar HID se descubre REV. La cola atiende primero a BAL, que estaba esperando, y después a REV.

**DFS usa una pila.** El último punto que entra sale primero. El código apila las salidas en orden inverso al del archivo para explorar primero la primera conexión que se escribió. Marca cada punto al extraerlo por primera vez. Si vuelve a aparecer en la pila por un ciclo o un tramo paralelo, lo descarta. Así obtiene el orden del DFS recursivo usando un ciclo de Java.

**Para hallar los inalcanzables**, el programa toma el conjunto visitado por BFS y recorre la lista de todos los puntos. Devuelve los que faltan. **Para hallar las aisladas**, recorre todos los tramos abiertos, marca ambos extremos y devuelve los puntos sin marca. Basta una conexión abierta de entrada para que un punto deje de estar aislado. El propio origen es alcanzable mediante un recorrido de cero tramos.

Los recorridos admiten cualquier modo de transporte presente en el archivo. Esta etapa responde si existe conexión física abierta en el sentido indicado. Las restricciones de un itinerario personal, como disponer de automóvil o contar cambios de línea, corresponden a la selección de rutas.

## Qué hace cada archivo de esta etapa

| Archivo | Función y relación con el resto |
| --- | --- |
| `src/movilidad/ExploradorRed.java` | Recibe el `Grafo` que creó el cargador. Busca ubicaciones y usa las salidas de cada vértice para los recorridos. Comprueba el estado y el sentido de cada lado. |
| `src/movilidad/Main.java` | Interpreta la consulta, carga el JSON una vez y llama al explorador. Imprime el ID junto al nombre. Si se pide un origen, aprovecha el BFS ya calculado al imprimir los inalcanzables. |
| `ejecutar.ps1` | Recibe `-Buscar`, `-Origen`, `-Aisladas` y `-Red`. Compila el proyecto y pasa los argumentos a Java. `ejecutar.cmd` sigue siendo el comando corto para usarlo en Windows. |
| `pruebas/movilidad/PruebasEtapa2.java` | Compara listas concretas de IDs con el resultado real. Usa los dos JSON de la etapa 1 y una pequeña red construida en memoria. |
| `evidencias/etapa-2.txt` | Conserva los comandos de Windows PowerShell, sus salidas y los resultados de las dos suites. |

La implementación usa la biblioteca estándar de Java. `ArrayDeque` ofrece operaciones de cola y pila. `LinkedHashSet` recuerda qué vértices se visitaron y conserva su orden. `HashSet` permite consultar si un punto tiene marca. `Normalizer` prepara los textos para comparar nombres con y sin acentos. La elección de vecinos, los recorridos, el tratamiento de cierres y las dos consultas de conectividad están escritos en `ExploradorRed`.

## Complejidad de los métodos

**V** y **E** son todos los vértices y conexiones. **Va** cuenta los vértices alcanzados y **Ea** sus conexiones salientes, incluidas las cerradas que se inspeccionan. **d** es el máximo de salidas examinadas en un punto. Los tiempos de las colecciones por clave son esperados y los IDs del recorrido se suponen de longitud acotada.

| Método | Tiempo | Espacio auxiliar y motivo |
| --- | --- | --- |
| Constructor de `ExploradorRed` y `origenPorId` | O(1) esperado | O(1). Guardar el grafo o localizar un origen en su índice. |
| `normalizar` | O(L) para texto usual en español de longitud L | O(L) para el texto preparado. |
| `buscar` | O(Q + S·Q) en el peor caso con S caracteres entre nombres e IDs y Q en la consulta | O(V + L + Q), con L la longitud del texto más largo. Compara subcadenas y copia referencias a coincidencias. Con textos y consultas breves el recorrido es lineal en V. |
| `bfs` | O(Va + Ea) | O(Va + d) para visitados, cola, resultado y la copia temporal de las salidas de un vértice. |
| `dfs` | O(Va + Ea) | O(Va + Ea) en el peor caso. Varios tramos pueden dejar el mismo destino pendiente en la pila. |
| `fueraDe` e `inalcanzablesTras` | O(V) | O(V). Comparan contra los puntos ya marcados. |
| `inalcanzablesDesde` | O(V + Ea) | O(V + d). Ejecuta BFS y obtiene su complemento. |
| `aisladas` | O(V + E) | O(V + E). El modelo devuelve una copia de la lista de lados y se marcan sus extremos abiertos. |

En la clase `Main`, `valor` valida un argumento de longitud L en O(L), `imprimirPuntos` necesita O(C) para producir C caracteres e `imprimirRed` visita los V puntos y E conexiones. `ejecutar` y `main` suman el costo de leer argumentos, cargar B bytes de JSON, ejecutar las consultas elegidas y escribir el resultado. Para `-Origen` con IDs acotados, esto da O(B + V + E + C) esperado. Los auxiliares de pruebas documentan su complejidad junto al método.

## Pruebas y evidencia para la exposición

Ejecuta `.\ejecutar.cmd -Pruebas`. Pasaron las 19 comprobaciones anteriores y las 24 nuevas. Entre las nuevas están las búsquedas sin acentos, el orden distinto de BFS y DFS, la parada con una sola entrada abierta, la conexión que vuelve al mismo punto y el rechazo de un origen desconocido. [Registro de ejecución](../evidencias/etapa-2.txt)

Para tu presentación, guarda una captura de `-Origen BEL` y otra de `-Origen ZOC`. Señala qué fila cambió al mover el origen y por qué `AIS` permanece en la lista global. Para demostrar el sentido con el ejemplo más pequeño, ejecuta `.\ejecutar.cmd -Red .\datos\red-minima.json -Origen NOR`. SUR queda fuera del recorrido y ambos puntos tienen una conexión abierta que los toca.
