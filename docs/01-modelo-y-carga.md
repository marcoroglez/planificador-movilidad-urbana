# Etapa 1 del planificador de movilidad urbana

Ya puedes cargar una red de calles y transporte desde un archivo, ver qué conexiones salen de cada punto y comparar sus datos. Para entender el modelo, sigue un viaje entre Bellas Artes e Hidalgo. Los lugares tienen nombres de CDMX y las conexiones, líneas, costos y tiempos se simularon para el ejercicio.

## Un viaje para explicar el grafo

Abre la carpeta del proyecto en VS Code. En **Terminal → Nueva terminal**, con PowerShell, escribe `.\ejecutar.cmd`. Busca **Palacio de Bellas Artes (BEL)**. Tres de sus cuatro salidas llegan a Hidalgo.

| ID | Modo | Distancia | Tiempo base | Factor de tráfico | Tiempo actual | Costo por tramo |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| P01 | A pie | 0.90 km | 12 min | 1 | 12 min | 0 MXN |
| T01 | Transporte, línea Centro | 1.00 km | 4 min | 1 | 4 min | 5 MXN |
| A01 | Automóvil | 1.10 km | 3 min | 1.5 | 4.5 min | 3 MXN |

En este ejemplo, caminar cubre menos kilómetros y el transporte tarda menos minutos. El automóvil tarda 3 × 1.5 = 4.5 minutos. El tráfico modifica su tiempo y conserva los 1.10 km. Para el regreso, hay que mirar las salidas de Hidalgo. Allí aparece la conexión peatonal P02 hacia Bellas Artes. Esa regla de consultar el punto de salida es lo que hace **dirigido** al grafo. Kilómetros, minutos y pesos son tres medidas distintas de cada conexión.

## Del archivo a la pantalla

1. **Los datos** están en `datos/cdmx.json`. JSON es texto con campos llamados, por ejemplo, `origen`, `destino` y `modo`. La lista `vertices` describe los puntos. La lista `aristas` conecta puntos usando sus identificadores. Para practicar con una sola conexión, ejecuta `.\ejecutar.cmd -Red .\datos\red-minima.json`. Deben aparecer SUR y NOR con un único tramo de ida.
2. **La lectura** ocurre en `src/movilidad/CargadorRed.java`. Jackson interpreta el texto. El cargador crea primero los vértices para poder resolver después el origen y el destino de cada lado. Si falla un registro, informa el campo o la posición del error. El grafo completo se entrega al terminar.
3. **El modelo** lo construyen `Vertice.java`, `Lado.java`, `Modo.java` y `Grafo.java`, dentro de `src/movilidad`. Un vértice tiene identidad, nombre, coordenadas y dos contadores. Un lado guarda sus dos extremos y las propiedades de un tramo. El modo admite `PIE`, `TRANSPORTE` y `AUTOMOVIL`. El grafo registra vértices y lados por ID y guarda las conexiones que salen de cada vértice, una estructura llamada **lista de adyacencia**.
4. **La salida** la prepara `src/movilidad/Main.java`. Toma el nombre del archivo, pide al cargador una red e imprime los puntos con sus salidas. Una fila marcada como cerrada sigue contando para el grado del punto: el grado describe cuántas conexiones existen en la estructura.
5. **El lanzador** `ejecutar.cmd` inicia el script local `ejecutar.ps1` en una sesión temporal de PowerShell. El script encuentra el compilador Java, compila los fuentes en `build/clases` e inicia la clase elegida. Con `-Pruebas` ejecuta `pruebas/movilidad/PruebasEtapa1.java`. El archivo `.vscode/settings.json` indica al editor dónde están los fuentes y las bibliotecas.

## Qué se reutilizó de la actividad 4.1

En el `Main.java` del Escritorio, `Vertice.obtEtiqueta()` devuelve la identidad y `incGradoInt()` y `incGradoExt()` registran entradas y salidas. Se conservaron esas operaciones. También se conservaron los extremos de `Lado` y sus métodos `obtVInicial()` y `obtVTerminal()`. El grafo vuelve a comprobar que los extremos pertenezcan a la red antes de registrar una conexión.

En el ejercicio original, insertar dos lados con los mismos extremos incrementaba su multiplicidad. Para la red mixta se identifica cada lado por separado. Así P01, T01 y A01 pueden tener estados, modos y pesos diferentes. El original usaba `Conjunto` sobre una lista y construía una matriz booleana para recorrer los vecinos. La nueva clase `Grafo` mantiene un mapa de identificadores y una lista de salidas por punto. Java aporta esas colecciones; nuestra clase define qué se puede insertar, cómo se respetan los sentidos y cómo se actualizan los grados.

## Qué puede cambiarse en una red

| Dato del archivo | Regla que comprueba el programa |
| --- | --- |
| Nombre de red y ubicaciones | Los nombres y los IDs de puntos tienen contenido. Cada ID de punto es único. La latitud va de −90 a 90 y la longitud de −180 a 180. |
| Identidad del tramo | Cada ID de arista es único. El origen y el destino deben existir en `vertices`. El regreso se escribe como otra arista cuando corresponde. |
| Modo y línea | `TRANSPORTE` requiere una línea con nombre. `PIE` y `AUTOMOVIL` llevan `"linea": null`. En JSON, `null` indica que el campo carece de valor. |
| Pesos y tráfico | Distancia, tiempo base y costo son números finitos mayores o iguales a cero. El factor de tráfico es al menos 1. Para caminar vale 1. El tiempo resultante debe ser finito. |
| Estado | `abierta` acepta `true` o `false` (abierta o cerrada). Se lee al cargar el archivo. |

Este modelo registra costo en MXN por tramo. Las reglas de transbordo, la posibilidad de combinar automóvil con otros modos y la simulación periódica se definirán al construir las rutas. Si se elige A*, habrá que acordar también cómo garantizar que su estimación de distancia o tiempo sea válida para cualquier archivo admitido.

## Bibliotecas y trabajo propio

Los tres archivos `.jar` de `lib` son bibliotecas de Java incluidas en el proyecto. `jackson-core` lee los elementos del texto JSON. `jackson-databind` permite trabajar con el documento como un árbol de campos y listas. `jackson-annotations` aporta a Jackson las anotaciones de configuración que distribuye como dependencia. El lector de esta etapa accede a los campos directamente. Las versiones, las sumas de verificación y los avisos de licencia están en [TERCEROS.txt](../lib/TERCEROS.txt). Se usó Jackson 2.21 para la nueva implementación; el reporte cita Jackson 3 para el prototipo.

Jackson entrega los datos a nuestro cargador. El código del proyecto valida las referencias, construye el grafo, conserva los servicios paralelos, cuenta los grados y calcula el tiempo afectado por tráfico. Esta etapa usa las colecciones del JDK y una suite propia de pruebas. Puedes ejecutarla con los archivos incluidos y el Java de esta máquina.

## Complejidad de los métodos

**V** es el número de puntos, **E** el de conexiones (cada servicio paralelo cuenta), **d** las salidas del punto consultado, **B** los bytes del JSON y **L** la longitud de un texto o ID. Para accesos por ID se supone una buena distribución de las claves. Insertar en una lista dinámica es constante *amortizado*: alguna inserción amplía el arreglo, pero el costo promedio de una secuencia de inserciones se mantiene constante.

| Clase y métodos | Tiempo | Qué explica la cota |
| --- | --- | --- |
| `Vertice` constructor | O(L del ID + L del nombre) | Validar que los textos tengan contenido. Las coordenadas requieren un número fijo de operaciones. |
| `Vertice` accesores, registro en un grafo e incrementos de grados | O(1) | Leer o escribir un campo. Cada instancia pertenece a un solo grafo para que sus grados sean coherentes. |
| `Lado` constructor | O(L del ID + L de la línea) | Validar los textos, el modo y un número fijo de pesos. |
| `Lado` accesores y `tiempoActualMin` | O(1) | Cada consulta lee un campo o multiplica dos valores. `Modo` solo declara tres constantes. |
| `Grafo` constructor | O(1) | Inicializar las colecciones vacías. |
| `agregarVertice`, `agregarLado` | O(1) esperado amortizado con IDs acotados | Consultar índices, registrar el objeto y, para un lado, actualizar lista y grados. Con IDs de longitud variable se añade O(L). |
| `buscarVertice`, `buscarLado` | O(1) esperado con IDs acotados | Una consulta al mapa por clave. Calcular o comparar un ID largo puede costar O(L). |
| `vertices`, `lados`, `salidas` | O(V), O(E), O(d) respectivamente con IDs acotados | Se copia la lista de referencias para que quien la recibe pueda recorrerla sin modificar la estructura. La copia ocupa el mismo orden de espacio. |
| `CargadorRed.cargar` | O(B + V + E) esperado | Se lee el documento una vez y se inserta cada punto y cada lado. El árbol JSON y el grafo ocupan O(B + V + E) durante la carga. |
| `leerLado`, `extremo`, `arreglo`, `numero`, `texto` | O(1) esperado con campos e IDs acotados. `texto` puede ocupar O(L) de tiempo. | Número fijo de consultas y validaciones por registro. `Red` agrupa el nombre y el grafo y los devuelve en O(1). |
| `Main.main` | O(B + V + E) esperado más los caracteres impresos | Recorre cada punto y cada salida después de cargar la red. |
| `PruebasEtapa1` | O(B + V + E) esperado para un número fijo de casos con las muestras como entrada | Las comprobaciones consultan las listas y crean archivos temporales pequeños para las entradas inválidas. Cada método auxiliar incluye su costo en el fuente. |

## Pruebas y evidencia

Ejecuta `.\ejecutar.cmd -Pruebas`. El registro guardado contiene **19 comprobaciones aprobadas**. Nueve verifican redes válidas: conteos, intercambio de archivos, sentidos, paralelos, grados, parada aislada, tráfico, líneas y un cierre leído desde archivo. Diez comprueban el rechazo de datos inválidos, entre ellos IDs duplicados, destino desconocido, distancia negativa, campo faltante, modo desconocido y JSON truncado. [Salida de la etapa](../evidencias/etapa-1.txt)

Para la exposición, guarda una captura donde se vean juntos P01, T01 y A01, además de la última línea de la suite. El [registro del ejercicio original](../evidencias/actividad-4-1.txt) permite mostrar qué hacía el DFS de 4.1. La etapa siguiente propuesta consiste en buscar puntos por ID o nombre y recorrer las conexiones abiertas con BFS y DFS.
