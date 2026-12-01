# Planificador inteligente de rutas y movilidad urbana

Proyecto de Java para VS Code en Windows. La pregunta que guía el trabajo es cómo cambia el mejor viaje entre dos estaciones cuando se mide en kilómetros, minutos o cambios de línea. La página web dibuja la red del archivo, resalta el itinerario calculado en Java y recalcula la recomendación y sus alternativas ante cierres, reaperturas y cambios en los minutos de un tramo.

## Material para la entrega

La carpeta `entrega` reúne los archivos editables para la clase.

| Archivo | Cómo usarlo |
| --- | --- |
| [Guía del proyecto](entrega/01-guia-del-proyecto.docx) | Empieza aquí. Abre la web en VS Code, prueba un viaje y sigue los datos desde el JSON hasta las flechas del mapa. |
| [Informe de desempeño](entrega/02-informe-de-desempeno.docx) | Compara los resultados de Dijkstra y A* en 12 casos. Distingue los minutos del viaje de los microsegundos de cálculo. |
| [Investigación y reflexión individual](entrega/03-investigacion-y-reflexion.docx) | Lee la investigación y las fuentes. Cada integrante puede guardar su copia, reproducir una prueba y escribir su observación y conclusión. |
| [Presentación del equipo](entrega/04-presentacion.pptx) | Practiquen con las notas de las diapositivas. Para 10 minutos, los relevos son a los 3:20 y a los 6:40. |
| [Referencia de archivos y métodos](entrega/05-referencia-de-metodos.docx) | Busca el método por nombre para explicar cómo funciona, con qué se conecta y cuál es su complejidad. También se puede consultar [en VS Code](docs/06-referencia-metodos.md). |

Para repetir el experimento abre una terminal en esta carpeta y ejecuta `.\ejecutar.cmd -Desempeno`. Los seis viajes se prueban con los pesos iniciales y después de un paso de tráfico. [Cómo se midió](docs/06-desempeno.md) · [Mediciones originales](evidencias/desempeno.txt) · [Pruebas del programa](evidencias/etapa-5.txt)

## Abrir el proyecto

1. Abre VS Code y elige **Archivo → Abrir carpeta**.
2. Selecciona `Documentos\ChatGPT\grafos\PlanificadorMovilidadUrbana`.
3. Abre este `README.md`. Para leerlo con formato, presiona **Ctrl+Mayús+V**. Para escribir comandos durante las próximas etapas, usa **Terminal → Nueva terminal**.

## Abrir el planificador web

Desde la carpeta del proyecto, ejecuta este comando en la terminal de VS Code.

```powershell
.\ejecutar.cmd -Web
```

Abre la dirección que imprime la terminal (normalmente [127.0.0.1:8080](http://127.0.0.1:8080/)). Mantén el servidor en ejecución mientras consultas la red. Cuando termines, pulsa **Ctrl+C** en esa terminal. Para arrancar otra red en un puerto libre usa `.\ejecutar.cmd -Web -Red .\datos\red-minima.json -Puerto 0`.

Prueba **Bellas Artes → Hidalgo** con el perfil **Público**. Calcula primero por distancia y después por tiempo. Verás que la flecha resaltada cambia de P01 (caminata, 0.90 km) a T01 (línea Centro, 4 minutos). La pestaña **Conectividad** muestra los recorridos de BFS y DFS y las dos consultas de aislamiento. El navegador carga los datos, estilos y fuente desde esta máquina. [Guía de la etapa web](docs/04-interfaz-web.md) · [Evidencia de ejecución](evidencias/etapa-4.txt)

## Demostrar las rutas dinámicas

1. Calcula **Bellas Artes → Hidalgo** con **Público** y **Menor tiempo**. En el estado inicial la línea Centro tarda 4 minutos y la caminata 12.
2. En **Editar tramos** elige **T01** y pulsa **Cerrar tramo**. La recomendación cambia a la caminata P01. Pulsa **Reabrir tramo** para recuperar la línea Centro. En ambos casos se actualiza el viaje sin pulsar de nuevo **Calcular ruta**.
3. Pulsa **Avanzar un paso**. En la muestra, T01 pasa a 14 minutos y la caminata mantiene sus 12 minutos. **Iniciar automático** avanza cada 10 segundos hasta que pulses **Pausar automático**. Puedes escribir los minutos de un tramo concreto para ensayar otro escenario.
4. Entre **Zócalo** y **Balderas**, elige una alternativa en **Opciones del viaje** para ver sus tramos y totales. El programa busca hasta dos alternativas permitidas que difieran por su secuencia de conexiones, sin repetir ubicaciones. **Restablecer simulación** recupera los valores del archivo y deja el reloj en pausa.

Las ediciones son en memoria y se comparten entre las pestañas del mismo servidor. Para reproducir las comprobaciones ejecuta `.\ejecutar.cmd -Pruebas`. [Guía de la etapa dinámica](docs/05-rutas-dinamicas.md) · [Registro de pruebas](evidencias/etapa-5.txt)

## Ejecutar el modelo de la etapa 1

Con la carpeta abierta en VS Code, escribe en la terminal de PowerShell:

```powershell
.\ejecutar.cmd
```

La primera línea identifica la red simulada de CDMX. Debajo aparecen 6 puntos y 12 conexiones. Para cargar un ejemplo de dos puntos o comprobar el proyecto, ejecuta estos comandos por separado:

```powershell
.\ejecutar.cmd -Red .\datos\red-minima.json
.\ejecutar.cmd -Pruebas
```

El lanzador abre una sesión de PowerShell para ejecutar el script local del proyecto. La política de esa sesión termina al cerrar el programa. [Documentación de Microsoft](https://learn.microsoft.com/es-es/powershell/module/microsoft.powershell.core/about/about_execution_policies?view=powershell-5.1)

La [guía del modelo y sus métodos](docs/01-modelo-y-carga.md) explica las tres opciones de Bellas Artes a Hidalgo, qué proviene de la actividad 4.1 y cuánto cuesta cada operación. La [evidencia de la etapa 1](evidencias/etapa-1.txt) conserva la salida de ambos archivos y de las 19 comprobaciones.

## Buscar y recorrer la red de la etapa 2

Para buscar un lugar por nombre, consultar qué se alcanza desde Bellas Artes y listar las ubicaciones aisladas de toda la red, prueba cada comando en la misma terminal.

```powershell
.\ejecutar.cmd -Buscar "Bellas Artes"
.\ejecutar.cmd -Origen BEL
.\ejecutar.cmd -Aisladas
```

`-Origen` por sí solo muestra los órdenes de visita de BFS y DFS, los destinos inalcanzables y la lista global de aisladas. Usa el ID tal como aparece en los resultados de `-Buscar`. Puedes cambiar de archivo, por ejemplo con `.\ejecutar.cmd -Red .\datos\red-minima.json -Origen NOR`. [Guía de búsqueda y recorridos](docs/02-busqueda-y-recorridos.md) · [Evidencia de ejecución](evidencias/etapa-2.txt)

## Planear un viaje en la etapa 3

Agrega un destino para obtener un itinerario. Ejecuta estos dos comandos en la misma terminal para comparar cómo cambia un viaje del Zócalo a Balderas:

```powershell
.\ejecutar.cmd -Origen ZOC -Destino BAL -Criterio TIEMPO
.\ejecutar.cmd -Origen ZOC -Destino BAL -Criterio TRANSBORDOS
```

Por tiempo, Dijkstra y A* eligen dos líneas y tardan 12.5 minutos. Al minimizar transbordos, la primera parte se hace a pie y el viaje dura 22.5 minutos con cero cambios. La primera subida cuenta como cero; cambiar de línea suma uno incluso cuando se camina entre servicios. El desempate es por minutos con el tráfico del archivo.

| Opción | Valores | Predeterminado |
| --- | --- | --- |
| `-Criterio` | `DISTANCIA`, `TIEMPO`, `TRANSBORDOS` | Distancia en km |
| `-Perfil` | `PUBLICO` (transporte y caminatas), `PIE`, `AUTOMOVIL` | Público |
| `-Algoritmo` | `DIJKSTRA`, `ASTAR`, `COMPARAR` | Comparar Dijkstra y A* para kilómetros o minutos. Transbordos usa Dijkstra por punto y última línea con el perfil público. |

Para probar el automóvil, ejecuta `.\ejecutar.cmd -Origen BEL -Destino HID -Perfil AUTOMOVIL -Criterio TIEMPO`. El tramo A01 tarda 4.5 minutos con tráfico. Para repetir las tres suites usa `.\ejecutar.cmd -Pruebas`. [Guía de rutas y complejidades](docs/03-rutas-y-transbordos.md) · [Evidencia de la etapa 3](evidencias/etapa-3.txt)

## Punto de partida

La fuente elegida para reutilizar partes de la actividad 4.1 es `C:\Users\marco\Desktop\Main.java`. En ese archivo, `Main` ejecuta el ejemplo. `Conjunto` evita duplicados mediante una lista. `Vertice` guarda la etiqueta y cuenta entradas y salidas. `Lado` conserva el sentido de una conexión y su multiplicidad. `Grafo` coordina altas, consultas, una matriz de conexiones y la búsqueda en profundidad. La [ejecución del archivo original](evidencias/actividad-4-1.txt) incluye el comando para repetirla y la huella del archivo.

Al ejecutar el ejemplo en esta máquina, DFS encontró el camino `5 → 2 → 3 → 4 → 6 → 7`. También existe `5 → 2 → 3 → 7`. DFS sigue una rama hasta agotarla y por eso el orden de los vecinos influye en la primera ruta que encuentra. Es un ejemplo que se puede explicar en la exposición antes de presentar Dijkstra.

El nuevo modelo conserva la etiqueta, el conteo de entradas y salidas y los extremos dirigidos de cada lado. En la actividad, agregar dos veces los mismos extremos aumenta un contador. Ahora cada conexión tiene identidad propia para guardar su línea, tiempo, distancia y estado. Los tres modos elegidos son caminata, transporte público y automóvil.

## Entorno comprobado en Windows

| Comprobación | Resultado observado |
| --- | --- |
| Editor | VS Code 1.146.0 con extensiones para Java y depuración. |
| Compilar y ejecutar | El JDK incluido con la extensión Java de Red Hat contiene `javac.exe` y `java.exe` 25.0.4.1. Los dos funcionaron por ruta completa. El primero convierte el código fuente en clases ejecutables y el segundo las ejecuta. |
| Compatibilidad | Se compiló la actividad de referencia con `--release 17` y se ejecutó su ejemplo. Dio camino de 5 a 7, ausencia de camino de 4 a 0 y grado de entrada 3 para el vértice 4. |
| Servidor local | Una prueba temporal inició el servidor HTTP incluido en Java. Un cliente en la misma máquina recibió `HTTP 200 - Hola desde Java`. El código 200 indica que la solicitud se atendió correctamente. |
| Maven | En la terminal revisada, los comandos `mvn`, `javac` y `java` no están en PATH, la lista de carpetas donde Windows busca comandos. Maven sirve para compilar, probar y obtener bibliotecas. El compilador y el servidor ya se probaron sin él. |

El reporte describe 48 pruebas aprobadas del prototipo urbano anterior. La evidencia de este reinicio comienza con las comprobaciones de Windows de la tabla. El reporte también documenta pendientes del prototipo: buscar por nombre desde la web, minimizar transbordos, controlar cierres, recalcular automáticamente, ofrecer alternativas distintas, analizar zonas aisladas y medir varias ejecuciones.

## Etapas del proyecto

| Etapa | Alcance | Comprobación |
| --- | --- | --- |
| 1. Modelo y archivos · completada | Grafo propio con ubicaciones y conexiones dirigidas a pie, en transporte y en automóvil. Cada conexión tiene un identificador y pesos separados para distancia, tiempo y costo. | Se cargaron dos redes sin editar Java. Se verificaron el sentido único, tres conexiones paralelas y el rechazo de destinos inexistentes y pesos inválidos. |
| 2. Búsqueda y recorridos · completada | Búsqueda por ID o nombre, BFS y DFS dirigidos sobre conexiones abiertas, destinos inalcanzables desde un origen y ubicaciones sin entradas ni salidas abiertas. | Se probaron ambas redes, órdenes de visita, cambios de origen, cierres, ciclos y conexiones paralelas. |
| 3. Rutas ponderadas y transbordos · completada | Dijkstra y A* optimizan kilómetros o minutos. Dijkstra por estación y última línea minimiza cambios y desempata por tiempo. | Ambos algoritmos coincidieron en las 216 consultas de CDMX. Al minimizar cambios, el viaje ZOC–BAL pasó de dos líneas a una. |
| 4. Interfaz web · completada | Grafo con flechas por conexión, selección de nodos, itinerarios, comparación de algoritmos y conectividad. | Se comprobó en Edge el cambio de flecha P01 a T01, un destino inalcanzable y la vista móvil. La suite HTTP también comprobó la segunda red. |
| 5. Rutas dinámicas · completada | Cerrar y reabrir, editar minutos, avanzar por paso o cada 10 segundos y comparar hasta dos alternativas. La web recalcula el viaje activo también al aparecer una mejor opción. | Pasaron 155 comprobaciones acumuladas. En Edge, cerrar T01 cambió la flecha a P01 y reabrirlo recuperó T01. |
| 6. Evidencia y entrega · completada | Guía de uso, referencia de métodos, informe de desempeño, investigación y hoja individual en Word. Presentación de nueve diapositivas con notas y diez minutos repartidos entre tres integrantes. | Dijkstra y A* coincidieron en los 12 casos del experimento. El informe distingue los estados explorados de la mediana en microsegundos. Cada integrante completa su reflexión con una prueba propia. |

## Decisiones y herramientas

La interfaz web y el reto dinámico forman parte del alcance. Se acordó una red mixta de calles y transporte de CDMX con datos simulados e intercambiables. Los datos se guardan en JSON y se leen con Jackson. Se confirmó A* como segundo algoritmo junto a Dijkstra, que es obligatorio para el proyecto.

JSON es texto con campos identificados por nombre. Por ejemplo, `"distanciaKm": 0.9` indica una distancia en kilómetros. Jackson lee esos campos en Java. El cargador comprueba que los extremos de cada conexión existan y que sus pesos sean válidos antes de agregarla al grafo. [Documentación de Jackson](https://github.com/FasterXML/jackson-databind#use-it)

Para la web, el servidor incluido en Java puede responder a un navegador local. El diseño del grafo, las reglas de tránsito, la exploración de vecinos, la actualización de distancias, la reconstrucción de rutas y el conteo de transbordos son responsabilidad del proyecto. El perfil público permite caminar entre servicios. El perfil de automóvil usa únicamente tramos de automóvil.

## Cómo leer las complejidades

Aquí `V` cuenta ubicaciones y `E` conexiones dirigidas. En la actividad 4.1, leer la etiqueta de un vértice cuesta `O(1)` si su longitud está acotada. Buscar una etiqueta recorriendo la lista cuesta `O(V)`. Su DFS construye una matriz y el método completo puede tomar `O(V² + V·E)` con `O(V²)` de memoria para la matriz. Con las listas de salidas de este proyecto, BFS y DFS recorren la red en `O(V + E)`. La [referencia de métodos](docs/06-referencia-metodos.md) explica las cotas y los supuestos de cada componente.
#   g r a f o s - p a l e t t a  
 