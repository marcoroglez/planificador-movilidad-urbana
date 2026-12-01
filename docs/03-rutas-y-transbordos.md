# Etapa 3 del planificador de movilidad urbana

¿Conviene caminar o tomar una línea para ir de Bellas Artes a Hidalgo? En la red simulada, caminar por P01 cubre 0.90 km en 12 minutos. Tomar la línea Centro por T01 cubre 1.00 km en 4 minutos. El origen y el destino son idénticos. Lo que determina el itinerario es la medida que queremos minimizar.

## Prueba un viaje en VS Code

Abre la carpeta del proyecto y elige **Terminal → Nueva terminal**. Ejecuta los dos comandos por separado. El perfil predeterminado `PUBLICO` permite caminar y usar transporte público. En cada consulta se ejecutan Dijkstra y A* sobre el mismo grafo.

```powershell
.\ejecutar.cmd -Origen BEL -Destino HID -Criterio DISTANCIA
.\ejecutar.cmd -Origen BEL -Destino HID -Criterio TIEMPO
```

La salida identifica cada tramo y sus dos extremos. Los totales de kilómetros, minutos y MXN se calculan sobre el itinerario completo. La comparación comprueba que los dos algoritmos coincidan en el peso elegido, con una tolerancia numérica. Dos itinerarios diferentes pueden empatar. Cuando el origen coincide con el destino, el viaje tiene cero tramos. Si ningún tramo permitido lleva al destino, el programa indica que no hay ruta.

Para consultar solo A* en automóvil, usa `.\ejecutar.cmd -Origen BEL -Destino HID -Criterio TIEMPO -Algoritmo ASTAR -Perfil AUTOMOVIL`. El tramo A01 tarda 3 × 1.5 = 4.5 minutos. El tercer perfil, `PIE`, solo admite caminatas. Para resolver otro archivo, añade `-Red` y su ruta, y elige IDs de esa red.

## Por qué ambos algoritmos pueden elegir el mismo tramo

**Dijkstra** mantiene el mejor peso conocido desde el origen hasta cada punto. Llama `g` a ese peso acumulado. Una cola de prioridad entrega la llegada de menor `g`. Al explorar cada salida abierta del perfil, el programa suma el peso del tramo. Si mejora la llegada conocida, guarda el nuevo peso y la conexión exacta por la que llegó. Este paso se llama *relajación*. Al sacar el destino con su mejor llegada vigente, reconstruye el viaje siguiendo las conexiones guardadas hacia atrás. Entre pesos no negativos, esa llegada es óptima. [Artículo original de Dijkstra](https://doi.org/10.1007/BF01386390)

**A\*** hace las mismas mejoras, pero ordena las llegadas por `g + h`. La estimación `h` representa cuánto peso falta hasta el destino. Para obtenerla, el programa calcula con Haversine la distancia geográfica directa entre coordenadas. Después examina los tramos abiertos y permitidos con separación geográfica positiva. El menor cociente entre el peso del tramo y esa separación sirve de escala. Para distancia la escala se limita a 1. Para tiempo se mide en minutos por kilómetro. Por eso la misma fórmula puede orientar una búsqueda por kilómetros o por minutos. [Artículo original de Hart, Nilsson y Raphael](https://doi.org/10.1109/TSSC.1968.300136)

Antes de buscar, A* comprueba que para cada tramo permitido de `u` a `v` se cumpla `h(u) ≤ peso(u,v) + h(v)`. La estimación en el destino vale cero. Si un archivo trae un atajo de peso cero entre lugares separados, una escala inutilizable o valores que incumplen la comprobación, el programa usa `h = 0` y la prioridad queda en `g`. Así también se pueden cargar redes simuladas con pesos distintos de los que sugeriría un mapa real.

## Cómo se cuenta un transbordo

El primer abordaje cuenta como cero cambios. Una caminata conserva la última línea usada. Volver a subir a esa línea mantiene el conteo y subir a otra lo incrementa. El algoritmo compara primero el número de cambios y, entre viajes con igual número, los minutos con tráfico. Un viaje enteramente a pie puede ganar con cero cambios.

```powershell
.\ejecutar.cmd -Origen ZOC -Destino BAL -Criterio TIEMPO
.\ejecutar.cmd -Origen ZOC -Destino BAL -Criterio TRANSBORDOS
```

| Criterio | Itinerario de Zócalo a Balderas | Cambios | Minutos | MXN |
| --- | --- | ---: | ---: | ---: |
| Tiempo | T03 por Centro y T05 por Alameda, con cambio en Bellas Artes | 1 | 12.5 | 10 |
| Transbordos | P03 a pie hasta Bellas Artes y T05 por Alameda | 0 | 22.5 | 5 |

Para recordar en qué línea llegó una persona, este Dijkstra usa un estado por **punto y última línea**. Llegar a Bellas Artes en Centro y llegar caminando desde el origen producen estados distintos. Al abordar Alameda, cada estado genera un conteo diferente. `TRANSBORDOS` usa este algoritmo y el perfil `PUBLICO`.

## Archivos y conexión entre componentes

| Archivo | Responsabilidad |
| --- | --- |
| `ejecutar.cmd` y `ejecutar.ps1` | El primero inicia el lanzador de Windows. El segundo compila Java y pasa el origen, destino, criterio, algoritmo y perfil a la aplicación. |
| `src/movilidad/Main.java` | Carga el JSON con `CargadorRed` y entrega a `SalidaRutas` el grafo y las opciones de la consulta. |
| `src/movilidad/SalidaRutas.java` | Elige el motor, mide la llamada, compara los resultados de distancia o tiempo e imprime los tramos. |
| `src/movilidad/PlanificadorRutas.java` | Implementa Dijkstra y A*, filtra las salidas de `Grafo`, conserva la arista ganadora y suma los pesos de los objetos `Lado`. |
| `src/movilidad/RutasTransbordos.java` | Mantiene las mejores llegadas por punto y última línea. Reutiliza el cálculo de los totales de `PlanificadorRutas.Resultado`. |
| `pruebas/movilidad/PruebasEtapa3.java` | Comprueba rutas calculadas a mano, atajos, cierres, filtros de modo, empates por tiempo y viajes entre todos los pares de la red de muestra. |

La cola de prioridad, los mapas y `BigDecimal` pertenecen a la biblioteca estándar de Java. La cola ordena propuestas y los mapas guardan mejores llegadas. `BigDecimal` suma los valores decimales que entrega el modelo para que la acumulación mantenga su precisión al comparar propuestas. Los pesos iniciales y los totales que expone el resultado son de tipo `double`. Jackson sigue leyendo los archivos. La relajación, la estimación, el conteo de cambios y la reconstrucción están implementados en el proyecto.

## Qué cuesta cada operación

Aquí **V** cuenta ubicaciones, **E** conexiones dirigidas y **K** tramos del itinerario. Para transbordos, **S** cuenta estados alcanzados y **T** las salidas examinadas desde esos estados. Inspeccionar el mismo punto con dos últimas líneas distintas puede contribuir dos veces a T. Las cotas suponen identificadores y precisión numérica acotados y el costo esperado de consultar mapas por clave.

| Clase y métodos | Tiempo | Espacio auxiliar o motivo |
| --- | --- | --- |
| `PlanificadorRutas.calcular` | O((V + E) log(2 + E)) esperado | O(V + E). La cola puede conservar propuestas antiguas que se descartan al extraerlas. |
| `heuristica` y `kmDirectos` | O(V + E) para preparar y comprobar las estimaciones. O(1) por distancia geográfica. | O(V + E) con las copias de vértices y lados del grafo. |
| `reconstruir`, `Resultado.deTramos` y constructor de `Resultado` | O(K) cada uno | O(K) para reconstruir y conservar la secuencia de conexiones. |
| `punto`, `peso`, `admite`, `totalFinito`, `sinRuta`, accesores y constructores simples | O(1) esperado | O(1). Incluye localizar un ID, seleccionar una medida y consultar un campo. |
| `RutasTransbordos.calcular` | O((S + T) log(2 + T)) esperado | O(S + T). Guarda llegadas a estados y propuestas pendientes. |
| `RutasTransbordos.avanzar` y `reconstruir` | O(1) por avance y O(K) por reconstrucción | O(1) por propuesta y O(K) para recuperar el viaje. Los registros y el constructor de esta clase cuestan O(1). |
| `SalidaRutas.mostrar`, `ejecutar`, `imprimir`, `opcion` y `comparar` | Mostrar ejecuta una o dos búsquedas más la impresión. Imprimir cuesta O(K + C) para C caracteres, normalizar una opción de longitud L cuesta O(L) y comparar dos pesos cuesta O(1). | La salida se escribe tramo por tramo. `Main` añade la lectura de los argumentos y la carga inicial del JSON. |
| `PruebasEtapa3.compararPares` | O(V²·P·D·R) para P perfiles, D criterios y R el costo de una consulta y su verificación | Evalúa cada par de origen y destino, incluso pares iguales. Los demás auxiliares indican su costo junto al método. |

## Cómo guardar y explicar la evidencia

Ejecuta `.\ejecutar.cmd -Pruebas` para correr las tres suites. Pasaron 19 comprobaciones de la etapa 1, 24 de la etapa 2 y 38 de la etapa 3, **81 en total**. Dentro de las pruebas nuevas, la comparación exhaustiva cruza seis orígenes, seis destinos, tres perfiles y dos criterios. Son **216 consultas comparadas**, cada una con una ejecución de Dijkstra y otra de A*. El registro contiene los comandos, su salida y el resumen de las comprobaciones. [Evidencia de la etapa 3](../evidencias/etapa-3.txt)

Para la exposición, captura las dos filas de Bellas Artes a Hidalgo y los dos viajes de Zócalo a Balderas. El contador de **estados expandidos** incluye el destino al extraerlo de la cola. El de **tramos evaluados** incluye salidas que luego se descartan por cierre o perfil. La comprobación previa de la heurística cuenta en el tiempo de A* y queda fuera de esos dos contadores. Los milisegundos corresponden a una ejecución. El reporte de desempeño pendiente comparará repeticiones bajo las mismas condiciones. También quedan la interfaz web, los cambios dinámicos de tráfico y cierres, las rutas alternativas y los entregables finales de reflexión y presentación.
