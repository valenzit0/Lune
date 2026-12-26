<div align="center">
  <img src="readme-res/logo.png" width="20%" />
  <br><br>
  <p align="center">
  </p>
  <p align="center">
    Lune es un reproductor de música minimalista y elegante para Android, diseñado con un enfoque en la estética y una experiencia de usuario premium. Cuenta con una interfaz moderna en Jetpack Compose, compatibilidad con colores dinámicos y un sistema único de widgets de alta calidad con efecto de desenfoque oscuro.
    
    Versión actual: 2.4.0
  </p>
</div>

## 🔒 Privacidad y Seguridad

Lune está hecho para la privacidad y comparte principios:

- **Cero Acceso a Internet**: La app no contiene el permiso de `INTERNET` . Nunca se conectará a ninguna red, servidor o servicio.
- **Sin Rastreadores**: Cero SDKs de analíticas, sin telemetría, sin reportes de crash, sin anuncios.
- **100% Offline**: Todo el audio se reproduce desde tu almacenamiento interno. Sin streaming, no requiere cuenta, no depende de la nube.
- **Sin Recolección de Datos**: Lune no reúne, guarda, o transmite datos personales. Todo se queda en tu dispositivo.
- **Open Source**: El código fuente está publicado para que cualquiera pueda auditarlo.
- **Permisos Mínimos**: Únicamente se pedirán permisos necesarios para la reproducción y el funcionamiento de la app.

## ✨ Características
*Interfaz y personalización visual*
- **Interfaz moderna:** Desarrollada con Jetpack Compose para ofrecer una experiencia fluida y adaptable (incluye compatibilidad con orientación horizontal y ventanas flotantes/multiventana).
- **Diseño modular del reproductor:** Editor en vivo que permite mostrar, ocultar y reordenar los 7 bloques de la pantalla de reproducción (*Carátula*, *Información de pista*, *Etiquetas de audio*, *Letras en línea*, *Barra de progreso*, *Controles principales* y *Accesos rápidos*), además de personalizar 4 espacios de acceso rápido con funciones a elección (*Favorito*, *Cola*, *Ecualizador*, *Letras*, *Temporizador*, *Velocidad de reproducción*, *Abrir carpeta*, *Añadir a playlist*, *Aleatorio*, *Repetir*, *Compartir* y *Salida de audio*).
- **Diseño modular de la pantalla de inicio:** Permite organizar y adaptar las secciones visibles de la pantalla principal según tus preferencias.
- **Personalización de la carátula del reproductor:** Ajusta la forma (cuadrada, vinilo, jewel case y cassette) y escala: 
  - **Vinilo interactivo:** Disco giratorio con aguja y control de avance (*scrubbing*) directamente sobre la carátula.
  - **Jewel Case:** Carátula estilo caja de cristal con efecto reactivo al giroscopio del dispositivo.
  - **Cassette retro:** Diseño con cinta animada según el progreso y etiqueta personalizada con la fuente de la app, título y artista.
  - **Letras sobre la carátula:** Alterna la carátula por la vista de letras sincronizadas directamente en el reproductor.
- **Fondos degradados inteligentes y efectos de desenfoque:**
  - Extracción dinámica de la paleta de colores de la carátula para generar fondos degradados adaptativos.
  - Desenfoque configurable de forma independiente para modo claro, oscuro y cinemático, además de controles translúcidos opcionales.
  - **Modo cinemático:** Carátula a pantalla completa con movimiento orbital sutil y degradado progresivo hacia los controles.
- **Modo Ambiente:** Vista de espera (*standby*) pensada para reproducir música en primer plano con una estética minimalista, accesible directamente desde la barra superior del reproductor.
- **Temas dinámicos y paletas de color:** Compatible con los colores del sistema, modo oscuro, negro puro para pantallas **AMOLED** y 6 paletas de color personalizadas para los controles (además de la paleta predeterminada del sistema).
- **Selector rápido de tema:** Botón integrado para alternar entre modo claro, oscuro o automático (según el ajuste del sistema).
- **Barra de progreso y mini reproductor expresivos:** Elige entre barra de progreso ondulada o lineal; el mini reproductor flotante incluye progreso circular ondulado, animación de colapso a burbuja minimizada y expansión fluida hacia el reproductor completo.
- **Widget premium:** Widget de pantalla de inicio con un efecto de desenfoque oscuro (*dark defocus*) impulsado por `RenderEffect` (Android 12+) y desenfoque por software de alta calidad como alternativa en versiones anteriores.
- **Visualizador:** Display de barras reactivo al ritmo de la música, con ajustes dedicados y compatibilidad de onda en el reproductor y el mini reproductor.

*Letras y tarjetas compartibles*
- **Letras en vivo:** Visor integrado con desplazamiento sincronizado, animaciones suaves, y salto táctil a cualquier verso.
- **Herramientas avanzadas de letras:**
  - Ajuste de sincronización (*offset*) en tiempo real con botones de `-0.5s`, `-0.1s`, `+0.1s`, `+0.5s` y restablecimiento.
  - Editor de letras integrado para añadir o corregir letras directamente desde la app.
  - Alternancia de alineación (izquierda o centrada) y multiplicador de velocidad de desplazamiento (`1x`, `2x`, `3x`, `5x`).
  - Opción para mantener la pantalla encendida mientras lees las letras y pantalla animada durante las transiciones de *Automix/Crossfade*.
- **Tarjetas compartibles:** Editor integrado para compartir tanto la canción actual como fragmentos de letras en formato visual de tarjeta (con plantillas como cita de letra de hasta 3 líneas desde el visor de letras y póster minimalista desde el reproductor).

*Wrapped y estadísticas*
- **Wrapped:** Resumen musical personalizado con funciones para explorar tu actividad y hábitos de escucha (como artistas, canciones y géneros más escuchados) y compartir los resultados, elegibles entre períodos de fechas `Hoy` `7D ` `30D` `1 Año` `Todo` `Elegir entre fechas`

*Reproducción y biblioteca*
- **Control de cola:** Gestión robusta de reproducción con modo aleatorio, repetición, persistencia de la cola y diálogo de repetición personalizada (manteniendo pulsado el botón de repetir).
- **Playlists:** Crea y administra tus propias listas de reproducción para organizar tu música por separado.
- **Automix y Crossfade:** Efecto de transición de 12 segundos al cambiar de canción para mezclas suaves y continuas.
- **Temporizador de apagado:** Programa el cierre automático de la reproducción (*desactivado*, `15m`, `30m` o `60m`).

*Audio HI-FI y ecualizador avanzado*
- **Audio HI-FI y etiquetas de calidad:** Compatibilidad con formatos de alta fidelidad y detección automática en pantalla mediante etiquetas (`HI-RES`, `HI-FI`, `HQ`), códec, profundidad de bits, frecuencia de muestreo y *bitrate*, además de un panel con detalles técnicos de la pista.
- **Ecualizador de 10 bandas:** Incluye múltiples preajustes y herramientas avanzadas de procesamiento de audio:
  - **Refuerzo de graves (Bass Boost):** Potencia extra en bajas frecuencias más allá de las bandas del ecualizador. Funciona como un desplazamiento invisible: los controles permanecen en su sitio mientras el hardware aplica el refuerzo.
  - **Audio espacial:** Ampliación virtual del escenario sonoro mediante el efecto `Virtualizer` de Android, con una rampa de transición suave al activar o desactivar.
  - **Potenciador de sonoridad (Loudness Enhancer):** Incrementa el volumen percibido sin distorsión (*clipping*). Usa `LoudnessEnhancer` de Android para hacer más audibles los pasajes suaves preservando el rango dinámico, con ganancia ajustable de `0` a `30 dB`.
  - **Balance:** Ajusta el panorama estéreo entre los canales izquierdo y derecho. El indicador en pantalla muestra `L` (izquierda total), `C` (centro) o `R` (derecha total), con un botón para volver al centro al instante. Se aplica en tiempo real y se conserva entre pistas.
  - **Reverberación (Reverb):** Simula distintos espacios acústicos alrededor del audio, desde una habitación pequeña hasta una sala de conciertos. Basado en `EnvironmentalReverb` (API 31+) con respaldo en `PresetReverb` para dispositivos anteriores. Incluye 6 entornos: *Room* (Habitación), *Hall* (Sala), *Plate* (Placa), *Stage* (Escenario), *Arena* (Estadio/Arena) y *Cathedral* (Catedral). Funciona de forma independiente al ecualizador.
  - **Tono y velocidad (Pitch):** Modifica la velocidad de reproducción y el tono juntos de `0.5x` (lento y grave) a `2.0x` (rápido y agudo) mediante `PlaybackParams` de Android. Útil para estudio vocal, práctica instrumental o experimentar con tus canciones.
  - **Procesador dinámico (Dynamics Processor):** Comprime el rango dinámico (la diferencia entre las partes más suaves y las más fuertes) mediante `DynamicsProcessing` de Android con compresión multibanda (MBC) y limitador rígido (*hard limiter*), independiente del ecualizador. Cuenta con 5 preajustes:
    - **Light:** Relación `1.5:1`, suavizado ligero.
    - **Medium:** Relación `3:1`, uso general.
    - **Strong:** Relación `5:1`, compresión intensa con limitación.
    - **Night:** Relación `8:1`, compresión agresiva + limitador (ideal para escuchar de noche sin molestar a los demás).
- **Formatos de audio compatibles:** Basado en `MediaPlayer` de Android, con soporte para `MP3`, `AAC` (`.aac` / `.m4a`), `FLAC`, `Vorbis` (`.ogg`), `Opus`, `WAV`, `WV` (WavPack), `ALAC`, `AMR`, `MIDI` y `MP2`.

*Idiomas*
- **Español e inglés:** Disponible en ambos idiomas.

## 📱 Screenshots

<p align="center">
  <img src="readme-res/1.png" width="140">
  <img src="readme-res/2.png" width="140">
  <img src="readme-res/3.png" width="140">
  <img src="readme-res/4.png" width="140">
  <img src="readme-res/5.png" width="140">
</p>

<p align="center">
  <img src="readme-res/6.png" width="140">
  <img src="readme-res/7.png" width="140">
  <img src="readme-res/8.png" width="140">
  <img src="readme-res/9.png" width="140">
  <img src="readme-res/10.png" width="140">
</p>

<p align="center">
  <img src="readme-res/11.png" width="140">
  <img src="readme-res/12.png" width="140">
  <img src="readme-res/13.png" width="140">
  <img src="readme-res/14.png" width="140">
  <img src="readme-res/15.png" width="140">
</p>

<p align="center">
  <img src="readme-res/16.png" width="140">
  <img src="readme-res/17.png" width="140">
  <img src="readme-res/18.png" width="140">
  <img src="readme-res/19.png" width="140">
  <img src="readme-res/20.png" width="140">
</p>
<p align="center">
  <img src="readme-res/21.png" width="140">
  <img src="readme-res/22.png" width="140">
  <img src="readme-res/23.png" width="140">
  <img src="readme-res/24.png" width="140">
  <img src="readme-res/25.png" width="140">
</p>
<p align="center">
  <img src="readme-res/26.png" width="140">
  <img src="readme-res/27.png" width="140">
</p>


