# ¿Qué algoritmo conviene en esta red?

En el viaje de Zócalo a Balderas, Dijkstra y A* encontraron **12.5 minutos** con el tráfico inicial. Dijkstra expandió cuatro ubicaciones y A* expandió tres. Aun así, la mediana del tiempo de cálculo fue **6.7 µs para Dijkstra y 11.5 µs para A***. Un microsegundo (µs) es una millonésima de segundo. Los minutos describen el viaje del pasajero. Los microsegundos describen el trabajo de la computadora.

## Repetir la medición en VS Code

1. Abre la carpeta `PlanificadorMovilidadUrbana` en VS Code. Desde **Terminal → Nueva terminal**, comprueba que el nombre de esa carpeta aparezca al final de la ruta.
2. Ejecuta `.\ejecutar.cmd -Desempeno`. El lanzador encuentra el JDK, compila la aplicación y el experimento, y muestra los resultados en la terminal.
3. Localiza `0 | ZOC→BAL` en las dos filas del paso inicial y compara las columnas correspondientes. Para ver qué cambia con el tráfico, busca `1 | ZOC→BAL`.
4. Conserva la salida de una ejecución completa si la usas al exponer. Puedes seleccionarla en la terminal y copiarla a un archivo de texto nuevo junto al [registro de la medición entregada](../evidencias/desempeno.txt).

El comando funciona con la web abierta o cerrada. Carga su propia copia de [cdmx.json](../datos/cdmx.json), mide en el paso 0 y avanza una vez para medir el paso 1. Todos los puntos de salida y llegada del experimento están en ese archivo. Cambiar los nombres de los IDs exige actualizar la lista de viajes del experimento.

## Cómo se obtuvo cada dato

- Se eligieron seis consultas para cubrir los tres perfiles, las dos medidas de peso y un destino aislado. Repetir las consultas en dos estados de tráfico produjo doce casos.
- Por cada caso, ambos algoritmos resolvieron el mismo viaje sobre la misma versión del grafo. Se realizaron 300 ejecuciones de calentamiento y 201 ejecuciones medidas por algoritmo. El orden del primero en ejecutarse se alternó para repartir ese efecto. El proceso de Java fue el mismo durante el experimento.
- La mediana es el valor que queda en la posición 101 cuando se ordenan las 201 duraciones. Se cronometró `PlanificadorRutas.calcular`, incluida la preparación de la heurística de A* y la reconstrucción del itinerario. La carga del JSON, el tráfico, la impresión, las alternativas y el dibujo del mapa ocurren fuera de ese intervalo.
- Un punto **expandido** es una entrada vigente que se extrae de la cola. Se cuenta el destino cuando se alcanza. Un **tramo evaluado** es una salida que la búsqueda inspecciona, incluso cuando luego la descarta por cierre o por perfil. La comprobación previa de la heurística tiene costo de tiempo y se lleva aparte de estos contadores.
- Después de cada par de ejecuciones se compararon la existencia del camino y su peso según el criterio. Dos itinerarios pueden empatar en peso aunque recorran tramos distintos. Un desacuerdo detiene el experimento y muestra la consulta que debe revisarse.

## Resultados que puedes explicar

Medición realizada en Windows 11, Java 25.0.4.1, una red de 6 ubicaciones y 12 conexiones dirigidas. Cada celda de búsqueda muestra ubicaciones expandidas / tramos evaluados / mediana en µs.

| Paso | Viaje y criterio | Óptimo | Dijkstra | A* |
| --- | --- | ---: | ---: | ---: |
| 0 | Bellas Artes → Hidalgo, público, tiempo | 4 min | 2 / 4 / 4.3 | 2 / 4 / 22.2 |
| 1 | Bellas Artes → Hidalgo, público, tiempo | 12 min | 3 / 5 / 3.1 | 2 / 4 / 14.3 |
| 0 | Zócalo → Balderas, público, tiempo | 12.5 min | 4 / 10 / 6.7 | 3 / 7 / 11.5 |
| 1 | Zócalo → Balderas, público, tiempo | 14 min | 3 / 7 / 3.3 | 3 / 7 / 8.4 |
| 0 | Bellas Artes → parada aislada, público, tiempo | Sin ruta | 4 / 9 / 3.8 | 4 / 9 / 10.2 |

Los dos algoritmos coincidieron en los doce casos. A* expandió menos ubicaciones en cuatro y empató en ocho. Dijkstra obtuvo la mediana menor en los doce. En esta implementación A* calcula y comprueba estimaciones geográficas para cada viaje. Ese trabajo ayuda a explicar por qué ahorrar una expansión en un grafo de seis puntos puede tener poco efecto sobre el tiempo total. Una predicción para redes más grandes requeriría medir otros tamaños. Al repetir la medición en la misma red se pueden reproducir el peso y los contadores. Los microsegundos varían con la carga del equipo y las optimizaciones de Java.

## Archivos y complejidad

[MedicionDesempeno.java](../pruebas/movilidad/MedicionDesempeno.java) define los viajes, usa [SimulacionTrafico.java](../src/movilidad/SimulacionTrafico.java) para fijar la red y llama al mismo [PlanificadorRutas.java](../src/movilidad/PlanificadorRutas.java) que utiliza la web. [ejecutar.ps1](../ejecutar.ps1) reconoce la opción `-Desempeno`. [ejecutar.cmd](../ejecutar.cmd) le pasa los argumentos desde Windows. La medición utiliza el reloj y el ordenamiento de la biblioteca estándar de Java.

En las cotas, **V** representa ubicaciones, **E** conexiones, **B** bytes del JSON, **C** casos incluyendo sus pasos de tráfico, **W** vueltas de calentamiento y **M** muestras por algoritmo. **R** es el tiempo de una consulta y **A** su espacio auxiliar. Para estas búsquedas, R está acotado por O((V + E) log(2 + E)) y A por O(V + E), con pesos e identificadores acotados y acceso esperado constante a los mapas.

| Método del experimento | Qué hace | Tiempo | Espacio auxiliar |
| --- | --- | --- | --- |
| `main` | Lee el archivo, crea dos vistas, recorre los casos y presenta el resultado global. | O(B + V + E + C·((W + M)·R + M log M)) | O(B + V + E + C + M + A) |
| `comparar` | Alterna los algoritmos, verifica el óptimo, recoge las duraciones y manda imprimir dos filas. | O((W + M)·R + M log M) | O(M + A) |
| `ejecutar` | Toma dos lecturas de reloj en torno a `calcular`. | O(R) | O(A) |
| `peso` | Obtiene kilómetros o minutos del resultado según el criterio. | O(1) | O(1) |
| `imprimir` | Ordena M tiempos, toma el central, convierte a microsegundos y escribe una fila. | O(M log M) | O(M) como cota conservadora del ordenamiento |
| `Viaje` y `Muestra` | Agrupan referencias y valores simples. Sus constructores y accesores leen o asignan un número fijo de campos. | O(1) | O(1) |

Para defender el resultado, señala primero el peso en minutos o kilómetros. Después explica qué cuentan las expansiones y cuánto tardó el cálculo. Termina mostrando qué ocurrió con la misma consulta al avanzar un paso de tráfico.
