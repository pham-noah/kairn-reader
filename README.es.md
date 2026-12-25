<img src="docs/readme/cover.png" alt="Kairn — un lector de EPUB sin conexión para Android. Una biblioteca de portadas en una pantalla, una página de lectura negro sobre negro en la otra." width="100%">

**Un lector de EPUB sin conexión para Android.** Tu biblioteca, tus notas y tu página se quedan en tu teléfono.

<p align="center">
<b>English</b> · <a href="README.es.md">Español</a> · <a href="README.fi.md">Suomi</a> · <a href="README.ja.md">日本語</a> · <a href="README.vi.md">Tiếng Việt</a> · <a href="README.zh-CN.md">简体中文</a>
</p>

<p>
<a href="https://github.com/pham-noah/kairn-reader/releases/latest"><img alt="Última versión" src="docs/readme/badge-release.svg"></a>
<img alt="Android 8.0 o posterior" src="docs/readme/badge-android.svg">
<img alt="443 pruebas, 0 fallos" src="docs/readme/badge-tests.svg">
<img alt="Apache-2.0" src="docs/readme/badge-licence.svg">
<img alt="Sin telemetría, sin cuenta, sin Play Services" src="docs/readme/badge-telemetry.svg">
<a href="https://discord.gg/tz42eZyNtD"><img alt="Discord" src="https://img.shields.io/badge/Discord-join-5865F2?style=flat&labelColor=555&logo=discord&logoColor=white"></a>
</p>

<p><a href="https://github.com/pham-noah/kairn-reader/releases/latest/download/Kairn-1.3.3.apk"><img alt="Descargar Kairn 1.3.3 — APK firmado, 6,3 MB" src="docs/readme/button-download.svg"></a></p>

Kairn lee los libros que ya tienes. Sin cuenta, sin suscripción, nada que importar: apúntalo a una carpeta o
deja que encuentre los EPUB que ya están en tu dispositivo. Android 8.0 o posterior.

| **Tus libros siguen siendo tuyos** | **Lectura en voz alta, bien hecha** | **Hecho para poder comprobarlo** |
| --- | --- | --- |
| Los libros se identifican por su contenido, así que renombrar o mover un archivo conserva cada subrayado y tu página. Posiciones, notas y ajustes son archivos planos en la carpeta de la app, uno por libro: nada que exportar, porque nada está escondido. | El texto a voz del propio teléfono lee desde donde estás hasta el capítulo siguiente, da a cada nombre de un capítulo su propia voz, marca la frase que está leyendo y sigue con la pantalla bloqueada. De 0,6× a 2,0×, por libro. | 443 pruebas se ejecutan en cada cambio, la suite instrumentada corre en un dispositivo real y [SPEC_STATUS.md](SPEC_STATUS.md) registra qué se midió, en qué y cuándo, incluidos los números que salieron mal. |

<p align="center">
<img src="docs/readme/library.png" width="29%" alt="La biblioteca en tema oscuro: una cabecera Library, filtros All, Want, Reading y Finished, un estante Continue reading con Pride and Prejudice al 6% y una cuadrícula de tres columnas de portadas con una barra de libros y orden debajo.">
<img src="docs/readme/reader.png" width="29%" alt="El lector mostrando Pride and Prejudice en negro sobre negro puro: el texto del capítulo llenando la página, y una barra inferior con el nombre del libro, 8 h 32 min restantes, un control de progreso y los botones More y Read aloud.">
<img src="docs/readme/library-ja.png" width="29%" alt="La misma biblioteca con la app en japonés: la cabecera dice ライブラリ, los filtros 読みたい 0, 読書中 1 y 読了 1, el estante 最近読んだ順, y cada portada lleva su progreso como 10%読了 y 42%読了; los títulos de los libros se quedan en su idioma.">
</p>

<p align="center"><sub><b>Izquierda:</b> la biblioteca, tema oscuro. <b>Centro:</b> lectura en el tono de página negro puro: la barra
inferior muestra el tiempo restante a tu velocidad de lectura, no un número de páginas. <b>Derecha:</b> el mismo estante con
la app en japonés, uno de los seis idiomas en que se distribuye: English, Español, Suomi, 日本語, Tiếng Việt, 简体中文. Las
tres son capturas de la app, dibujadas en el emulador donde corren las pruebas.</sub></p>

## Qué hace

- **Lee EPUB, sin un servidor en medio.** Apúntalo a una carpeta o deja que busque los EPUB de tu dispositivo; los
  abre con [Readium](https://github.com/readium/kotlin-toolkit), en el teléfono, sin conexión.
- **Lee en voz alta.** Texto a voz del sistema, voces por personaje, marcado de la frase que sigue la lectura,
  reproducción con la pantalla apagada y un temporizador que se detiene al llegar a un tiempo que elijas o al
  final del capítulo.
- **Guarda tu página y tus notas.** Subrayados, notas, marcadores, posiciones de lectura y estadísticas, como
  archivos junto a los libros, en una carpeta que puedes abrir con cualquier gestor de archivos.
- **Encuentra cosas.** Busca en los títulos y dentro de cada libro, con caché tras la primera pasada; índice,
  notas al pie con un botón para volver a donde estabas, un control de progreso de todo el libro.
- **Recibe libros de cualquier sitio.** Arrastra EPUB a una página en el navegador del ordenador por Wi-Fi, o
  explora un servidor de contenido Calibre o cualquier catálogo OPDS y baja un libro cuando lo quieras.
- **Se ve como tú lees.** Cinco tonos de página hasta el negro puro, tres tipografías incluidas, tu propia pareja
  de página y tinta, desplazamiento automático, dos columnas en una tableta y un horario nocturno que decide el
  tema por el reloj en lugar de por la suposición del teléfono.

<details>
<summary><b>Todo lo demás que hace</b></summary>

**Lectura.** Página o desplazamiento, con desplazamiento automático a una velocidad que fijas por libro; se detiene
mientras tu dedo está en la página y sigue cuando lo levantas. Tamaño del texto, interlineado y espacio entre
párrafos, márgenes, justificación, partición de palabras y texto vertical, por libro, con una acción para devolver
un libro a tus valores por defecto y una pantalla de valores de lectura que decide con qué se abre un libro intacto.
Luz cálida; brillo solo para esta app o el del sistema; pantalla completa. Un tiempo restante calculado con el
recuento real de palabras del libro y tu velocidad de lectura. Selecciona un pasaje para copiar, subrayar, anotar,
compartir como texto plano o buscar una palabra en la app de diccionario que ya tengas: Compartir y Buscar están
en la barra de selección y cualquiera de las dos se puede desactivar.

**La biblioteca.** Cuadrícula o lista; un libro que pertenece a una serie dice qué parte es, y Serie es un orden
que mantiene una serie unida en su propio orden; un estante «Continue reading» con el progreso de cada libro y
cuándo estuviste en él por última vez; orden, estado de lectura, colecciones y etiquetas que puedes renombrar o
borrar; varios libros a una colección o una etiqueta a la vez; carpetas vigiladas; portadas generadas para libros
sin portada; «Abrir con» desde cualquier gestor de archivos. Mantén pulsado un libro para **Sobre este libro**:
serie, descripción, editorial, fecha, idioma y tamaño del archivo, junto a las acciones que le corresponden.

**Notas y copia de seguridad.** Seis colores de subrayado, notas escritas sobre una selección y editadas después,
un marcador por capítulo, una lista por libro desde la que saltar, deshacer al borrar un subrayado, una nota o un
marcador, exportación en Markdown. Los subrayados de Kindle entran desde el propio `My Clippings.txt` del Kindle,
colocados al encontrar cada cita en el libro. Un registro de lectura guarda minutos por día, una racha y el número
de libros terminados. La copia de seguridad es un zip, opcionalmente con los archivos de los libros dentro; restaurar
combina o reemplaza. Apunta los ajustes a una carpeta una vez y allí llegará una copia sola cada pocos días,
conservando las más recientes.

**Meter libros.** Para añadir libros desde un ordenador en la misma Wi-Fi, abre la página de transferencia y
arrastra EPUB desde un navegador; la dirección lleva un código de cuatro cifras y nada más en la red puede
alcanzarla. Un **catálogo** funciona al revés: añade la dirección de tu servidor de contenido Calibre (o cualquier
catálogo OPDS) y explora sus estantes desde el teléfono, bajando un libro solo cuando lo tocas. El usuario y la
contraseña se quedan en este teléfono y no entran en ninguna copia de seguridad.

**Idiomas.** Inglés, Español, Suomi, 日本語, Tiếng Việt y 简体中文, cambiados desde los ajustes sin salir de la app,
con «Sistema» devolviendo la elección al teléfono. La elección sobrevive a un reinicio.

</details>

## Lo rápido que abre un libro

La parte lenta de abrir un EPUB es averiguar dónde empiezan sus páginas. Kairn lo mide una vez, en la primera
apertura, escribe el resultado junto al libro, y cada apertura posterior se salta ese recorrido.

| Qué | Medido |
| --- | --- |
| Primera apertura de *Frankenstein* (78.201 palabras) | 3.359 ms, una vez — 212 posiciones en un archivo de 2,7 KB |
| Segunda apertura, el mismo libro | **1.001 ms**, frente a 1.440 ms antes de la caché |
| Arrastrar el control a ~65 % en un libro reabierto | llega a la posición 133 de 212 — el archivo guardado navega, no es un número de páginas |
| Un archivo de caché corrupto | vuelve a medir el libro y lo reescribe: lento, nunca roto |

Un libro cuya caché falte, esté corrupta o anticuada cuesta un recorrido. Borra `PositionsCache` y las listas
guardadas se retiran solas.

<details>
<summary><b>Cómo se midieron, y cómo comprobarlo en tu teléfono</b></summary>

Cada número de arriba es una línea `KairnPerf` del propio registro de la app, anotada en
[SPEC_STATUS.md](SPEC_STATUS.md): no un cronómetro sobre una grabación de pantalla. El libro es *Frankenstein* de
Project Gutenberg, con 78.201 palabras; el dispositivo es el emulador tipo Pixel donde corre la suite instrumentada,
así que toma las cifras como la forma del coste y no como una promesa sobre tu teléfono.

    adb logcat -s KairnPerf      # positions n=… cached, openBook …ms, per book

El texto a voz se mide igual: la vinculación del motor (2.855 ms en ese emulador) corre fuera del hilo principal,
así que el lector es usable mientras ocurre, y el primer audio de un capítulo sigue a la división del capítulo por
233 ms.

</details>

## Instalación

**[Descarga el APK firmado](https://github.com/pham-noah/kairn-reader/releases/latest/download/Kairn-1.3.3.apk)** —
6,3 MB, versión 1.3.1, Android 8.0 o posterior.

Tres toques: abre el enlace en el teléfono, permite una vez instalar desde tu navegador, instala. Cada versión está
firmada con la misma clave dedicada, así que se instala sobre la anterior y tu biblioteca, tus páginas y tus ajustes
sobreviven.

Una vez instalado, Kairn se actualiza solo: Ajustes › Acerca de › **Buscar actualizaciones** (activado por defecto,
una vez al día) ofrece el nuevo APK, lo descarga, lo compara con el tamaño que publica la versión y se lo entrega al
instalador de Android.

<details>
<summary><b>F-Droid, y compilarlo tú mismo</b></summary>

**F-Droid:** todavía no está en el repositorio principal; llegará cuando el proyecto tenga la historia que piden sus
revisores.

La clave de publicación no está en el repositorio y no debe perderse: solo ella puede instalar sobre una instalación
existente. El ensamblado de la versión toma `storeFile`, `storePassword`, `keyAlias` y `keyPassword` de un
`keystore.properties` fuera de este repositorio, señalado con `KAIRN_KEYSTORE_PROPS`; sin él falla salvo que se pase
`-PallowUnsigned`, que es con lo que compilan CI y F-Droid.

</details>

## Privacidad

Kairn no hace ninguna petición saliente a menos que inicies la transferencia por Wi-Fi, descargues de un catálogo
que hayas añadido o dejes activada la búsqueda de actualizaciones. Analítica: ninguna. Informes de fallos: ninguno.
Cuentas: ninguna.

El servidor de transferencia solo escucha: el ordenador hace la petición, el servidor vive solo mientras esa pantalla
está abierta y no responde sin el código que se muestra en pantalla. Una conjetura equivocada se hace esperar, y la
espera es compartida, así que dieciséis sockets en paralelo no pueden recorrer un código de cuatro cifras en un
minuto.

<details>
<summary><b>Exactamente qué sale del teléfono, y para qué son los permisos</b></summary>

La búsqueda de actualizaciones es como mucho una petición al día, a `api.github.com`, preguntando a
[github.com/pham-noah/kairn-reader](https://github.com/pham-noah/kairn-reader) por su última versión. Envía el
nombre y la versión de la app como agente de usuario y nada más: ni identificador de instalación, ni de dispositivo,
ni de uso. Tiene su propio interruptor en los ajustes; con él apagado, la app no abre ninguna conexión saliente.

`INTERNET` se pide porque un socket la necesita incluso para escuchar. `MANAGE_EXTERNAL_STORAGE` es opcional: deja que
el escaneo vea los EPUB que ya están en el dispositivo, y el selector de carpeta cubre todo lo demás.

</details>

## Bajo el capó

Kotlin, Compose y Readium, sin ningún servidor en el camino, y un registro abierto de qué se midió, en qué y cuándo.

<details>
<summary><b>Cómo está hecho</b></summary>

Kotlin y Compose sobre SDK 36 (Android 16) con AGP 8.11.1 y Kotlin 2.1.0, y Readium Kotlin Toolkit 3.0.0 para
analizar y paginar EPUB: sin dependencias propietarias, sin Play Services. Los libros viven en una carpeta que
elige el lector; todo lo que Kairn sabe de ellos es JSON plano a su lado, escrito en un único ejecutor de E/S
serializado para que una ráfaga de ediciones no se entrelace. Posiciones, miniaturas y el índice de búsqueda son
cachés: cada una se puede reconstruir desde el propio libro, y por eso una corrupta es lenta y no fatal.

`tools/` guarda las comprobaciones: `gate.sh` ejecuta la suite, el lint y las pantallas (con `JAVA_HOME` apuntando a
un JDK que el wrapper acepta, para que nadie tenga que adivinar), `check_translations.py` exige paridad de claves,
argumentos de formato y categorías de plural, `round.sh` y `maestro.sh` manejan la app en un dispositivo.

**Las pruebas, hoy:** 443 pruebas en 49 clases, 0 fallos — 384 se ejecutan por defecto y 59 escenas de captura
quedan omitidas salvo que `KAIRN_SHOTS=1` las pida. Esa ejecución es `tools/gate.sh full`, 2026-12-19, sobre el
árbol que publicó 1.3.1.

    python3 tools/gate.sh quick     # la suite JVM (443 pruebas)
    python3 tools/gate.sh device    # la suite instrumentada, en un teléfono o emulador
    python3 tools/gate.sh full      # pruebas + lint + ensamblado
    python3 tools/gate.sh fast      # solo compilar, cuando solo quieres saber si compila

</details>

<details>
<summary><b>Lo que viene</b></summary>

**Traducciones.** Las cinco están escritas, y cada archivo se leyó contra la línea inglesa. Lo que todavía les falta
es alguien que haya crecido con ellas leyendo la app una vez; un lector nativo de vietnamita valdría la pena. Cada
texto visible es un recurso y cada recuento es un plural, así que el siguiente idioma está a un
`values-xx/strings.xml` de distancia.

**F-Droid**, cuando el proyecto tenga la historia que piden sus revisores.

</details>

## Estado

Joven y trabajo de una sola persona, publicado a medida que fue lo bastante bueno para usarlo: 1.3.1 es la versión
actual, y cada versión hasta ahora ha sido real — firmada, instalada sobre la anterior, con las notas diciendo qué
cambió. No es una app de tienda, todavía no está en F-Droid y las traducciones quieren lectores nativos. Esos son
los límites honestos.

## Gracias

[Readium Kotlin Toolkit](https://github.com/readium/kotlin-toolkit) (BSD-3-Clause) hace el trabajo con EPUB, y
AndroidX (Apache-2.0) todo lo demás. Literata y Manrope son copias incrustadas de las tipografías que usa la propia
interfaz de Kairn, ambas bajo la SIL Open Font License. Libron es © Nico Verbruggen, construida sobre Readerly y
Newsreader, también OFL; su licencia y aviso de copyright viajan en el APK en `assets/fonts/`.

## Licencia

Apache-2.0 — ver [`LICENSE`](LICENSE) y [`NOTICE`](NOTICE).

---

<sub>Este README es una traducción del original inglés; las correcciones son bienvenidas en un issue.</sub>
