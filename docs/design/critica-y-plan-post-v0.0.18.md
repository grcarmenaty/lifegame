# Crítica y plan de mejora, post-v0.0.18

> Estado: implementado por completo, de la v0.0.19 a la v0.1.0. Falta
> probarlo en teléfonos reales y con TalkBack.

**Cómo se ha hecho.** Lectura del código, simulación de 90 días con el
motor de diálogos y el corpus reales (300 partidas: 10 arquetipos × 6
opciones de tema × 5 semillas), reproducción de las reglas de economía sobre
las 120 majors del catálogo, y render de las pantallas reales con
Robolectric (411×891 dp, claro y oscuro). Una segunda revisión intentó
refutar cada hallazgo y corrigió varios.

**Límites.** Nada se ha probado en un teléfono ni con usuarios. Las
simulaciones suponen un uso concreto (unos 80 % de diarias cumplidas). Lo que
se dice sobre retención es criterio de diseño, no dato.

## 1. Diagnóstico

La idea es buena y distinta: una relación en lugar de puntos. La app que se
ejecuta hoy no la cumple, por tres razones:

1. **La relación está rota por bugs.** El daemon se presenta como si fuera
   la primera vez casi todos los días, y las notificaciones se callan para
   siempre a los pocos días.
2. **Lo que queda es un juego de puntos.** Tocar, sumar peso, llenar una
   barra, subir de nivel, perder puntos. Es lo que el documento de diseño
   llama "a worse Habitica".
3. **Los mejores momentos no se ven.** Completar, terminar el día, ganar un
   deseo y cerrar una major pasan casi sin celebración.

Hay mucho aprovechable: los 10 archivos base de diálogo son buenos, el tema
oscuro funciona, la voz al completar una quest gusta, y capítulos, boons,
caras y voces ya están en el modelo de datos.

## 2. Diálogos

### 2.1 El motor enseña casi siempre la misma frase

| Medido por daemon, 90 días (mediana) | Hoy | Arreglo mínimo |
|---|---|---|
| Días con el saludo de "primera vez" (de 76 aperturas) | 72 | 1 |
| Saludos distintos | 5 | 21–28 |
| Notificaciones en total | 3, la última entre el día 1 y el 3 | más de 5 al día |

- **Presentación eterna.** `conversationsHad` se lee pero nunca se escribe,
  así que `FirstConversation` siempre es cierta y gana a todo lo demás.
- **Cooldowns eternos.** `expiresAtPicks` se guarda y nunca se lee
  (`DialogueStateStore.loadState`). Cada grupo suena una vez en la vida.
- **Niveles mudos.** Las cuatro frases de nivel comparten un grupo: el
  daemon no comenta los niveles 3 y 4 (el banner sí aparece).
- **Frases imposibles.** Al menos 3.636 de 12.755 (28 %) no pueden salir
  por código. Entre ellas, las 1.881 de `COMPLETION`, que nadie pide.

**Aviso: no arreglar solo los cooldowns.** Hoy ese fallo tapa otros tres:

- `countDailyMinorsLapsed` cuenta como fallo una diaria hecha ayer. Los
  cuatro arquetipos duros reñirían a quien lo cumplió todo.
- Los avisos no tienen tope diario ni comprueban si queda algo abierto.
- Volverían a salir frases dañinas que hoy están ocultas (2.3).

### 2.2 La escritura: base buena, temáticas flojas

- **Base (615 líneas):** con carácter. *"New week, says the calendar. The
  moss doesn't read."*
- **Temáticas (12.140 líneas):** en gran parte el mismo guion con diez
  acentos. Un 37 % son casi copias de la misma frase en otro arquetipo; en
  Stoic × Friendship, el 100 %. Y el motor las prefiere a las base.
- **Sin memoria.** Solo 30 líneas nombran una quest. Ninguna menciona el
  boon, una major cerrada ni los días de ausencia.
- **Afirman lo que la app no sabe.** *"A month of real plates"* se activa
  con 10 puntos. *"You beat the sun up"* puede salir a las 11:59.
- **Encajes torpes al completar**, que sí se ven en cada toque: "Again
  tomorrow" en quests que no son diarias (2.492 de 2.880 no lo son), o "Oh?
  You let someone help carry it. Didn't think you had it in you." tras
  hablar con un terapeuta.

### 2.3 Tono dañino

En Nutrition, Recovery, Boundaries y Love hay líneas contrarias a la regla
de no culpar:

- *"Eat now or you'll binge at nine."*
- *"Breakfast, or skip it cleanly."* Esta es una notificación y puede salir hoy.
- *"Three liters minimum. Salt with every meal."*

Hay que retirarlas, no suavizarlas.

### 2.4 Conclusión

El problema no es la cantidad. Hay que **dejar de escribir por combinaciones
de arquetipo × tema** y escribir menos, reaccionando a hechos reales.

## 3. Loop de juego

- **La primera meta dura un día o dos.** El umbral es el *número* de minors,
  pero el progreso suma *peso*. En 87 de 120 majors del catálogo, la one-off
  premarcada ya basta por sí sola.
- **El clímax está escondido.** "Ready to close" y "Mark complete" solo
  existen en el detalle, a unos 1.850 dp de scroll. Al cerrar, los hábitos
  de esa major desaparecen de Daily y nadie propone el siguiente paso.
- **El nivel no abre nada.** Un usuario perfecto llega al 4 en unos 52–84
  días; después no hay horizonte. El banner invita a "hacer crecer" un boon,
  pero los boons no se pueden editar.
- **Se puede inflar.** Cerrar y reabrir una major da +25 cada vez: siete
  ciclos son nivel 4 sin hacer nada.
- **Castiga al que va despacio.** Con un acto semanal de peso 1, 8 de 10
  arquetipos siguen en 0 de atención tras un año.
- **El decaimiento no hace lo que dice.** La gracia se vuelve a aplicar en
  cada tick: el Drill Sergeant pierde 2,5 al día, no 5. Además sigue activo
  aunque apagues las notificaciones globales.
- **Terminar el día se ve igual que no tener nada:** "Nothing asked of you
  today."
- **Un toque accidental no se puede deshacer.**
- **Los deseos llegan en silencio** y se gastan con un botón "Spend". El
  diseño pide mantener pulsado y una respuesta en voz.
- **No hay pasado ni panteón:** ni historial, ni semana, ni daemons que se
  conozcan entre sí.

| Motivo para volver | Hoy | Debería ser |
|---|---|---|
| Día 3 | Algo de novedad al completar | El daemon recuerda algo que hiciste |
| Día 14 | Nivel 1–2 | Primera major cerrada, con ceremonia y elección |
| Día 60 | Una barra que se vacía cada 100 puntos | Un vínculo con historia y daemons que hablan entre sí |

## 4. Diseño y experiencia

- **Tema claro sin contenedores.** Fondo, tarjeta y fila son el mismo color
  (contraste 1,00:1); las quests parecen texto suelto.
- **Morado de Material** en banner, diálogos y selección, porque la paleta
  está a medio definir.
- **El daemon no es el protagonista.** Su cara mide 44 dp, se entra a él por
  un icono de ajustes y su página empieza con un formulario.
- **Sin animación ni háptica propias** en ningún momento emocional.
- **Invocación densa.** Unas 750 palabras y 24 casillas por major; con dos
  majors, "Next" queda casi cuatro pantallas abajo. El gesto Atrás de
  Android abandona el ritual y pierde todo.
- **Promesas falsas.** "→ grants" en cada major no concede nada, y "You can
  override individual lines later" no existe.
- **Accesibilidad.** Caras sin etiqueta, selección solo por color, sin
  encabezados, y el nombre se parte con letra grande.

### Fallos técnicos que afectan al usuario

- **Daily no cambia de día** si la app sigue viva: por la mañana puede
  seguir ocultando lo completado ayer.
- **Importar borra antes de cargar**, sin transacción. Un backup
  inconsistente deja el panteón a medias o vacío.
- **Android 13+:** el permiso de notificaciones solo se pide al apagar y
  volver a encender un interruptor que ya aparece encendido.
- **Tocar una notificación** con la app cerrada puede acabar en Daily en vez
  de en el daemon (reproducido en Robolectric).
- **Doble toque:** dos completados simultáneos pueden contar doble.
- **La CI no ejecuta ningún test**, tampoco al publicar.

## 5. Plan

Esfuerzo relativo: S, M, L.

### Fase 1 · v0.0.19 — Que lo que ya existe funcione (hecha)

Sin decisiones de producto pendientes. Una sola migración, v11 → v12.

**Bloque A: diálogos y avisos. Sale junto o no sale.**

1. Escribir `conversationsHad` y las fechas de primera/última conversación.
   Las frases de primera vez, de un solo uso, también en instalaciones
   existentes. (S)
2. Caducidad por reloj (`expiresAt`), no por número de picks, que puede
   bloquearse. Limpiar los cooldowns guardados. (M)
3. Frases de nivel de un solo uso, compartidas entre base y tema. "Primera
   major" solo cuando sea exactamente la primera. (S)
4. Lapso real: anterior a ayer y solo en majors abiertas. (S)
5. Avisos: máximo uno al día en total, nunca si no queda nada abierto. (S)
6. Retirar las líneas dañinas y añadir patrones prohibidos a
   `DialogueLintTest`. (S)
7. Ordenar primero por menos usada; preferir temáticas solo en hitos. (S)
8. Fijar el saludo del día en disco y renovarlo si cambia la franja o se
   completa la quest que nombra. (S)
9. "Tomorrow" solo en quests diarias; marcos neutros para las delicadas. (S)

**Bloque B: confianza.**

10. Deshacer al completar, con todo en una transacción. (M)
11. Refresco de Daily al volver a la app y a medianoche. (S)
12. Importación transaccional, con copia previa automática. (M)
13. Pedir el permiso tras la primera invocación y mostrar su estado real. (S)
14. Corregir la entrada desde notificación y el gesto Atrás del ritual. (S)
15. El +25 se concede una vez por major. Añadir `closedAt`. (S)
16. Quitar las promesas falsas y permitir editar boons. (S)
17. Paleta completa en claro y oscuro, y casilla visible por quest. (S)
18. **Registro de actos** (`act_log`): qué se completó, cuándo y para qué
    daemon, incluido en el backup. Cuanto antes, mejor: la historia que no
    se guarda hoy no se puede recuperar, y de ella dependen la memoria, las
    semanas y el consejo. (M)
19. Pausar el decaimiento si las notificaciones globales están apagadas,
    como ya se decidió en el roadmap. (S)
20. Tests en CI y en release, incluida la simulación de 90 días. (M)

**Hecho cuando**, en la simulación de 90 días: ≥ 20 saludos distintos,
presentación una sola vez, ningún saludo en más del 15 % de los días, ≤ 1
aviso al día, y 0 reproches tras un día completo.

### Fase 2 · v0.0.20 — Cerrar el loop (hecha)

1. **Lo hecho se queda visible** hasta medianoche, y el daemon cierra el día
   en su voz nombrando algo que hiciste. (M)
2. **Majors que duran.** Maduran por días con actividad (6, 12 o 20) o por
   un hito elegido, no por pesos. Migrar las existentes. (M)
3. **Cierre en Daily.** "X pide audiencia" → mantener pulsado → frase →
   pregunta opcional que va a Scripture. (M)
4. **Qué viene después:** renovar, profundizar, nueva o descansar. Se puede
   saltar; por defecto los hábitos continúan. (M)
5. **Página del daemon separada de la edición:** cara grande, frase de hoy,
   quests, deseos y Scripture. (L)
6. **Deseos con ritual:** aviso al ganarlos, elegir boon, mantener pulsado y
   respuesta en voz. (M)

**Hecho cuando** una major por defecto tarda al menos una semana en madurar
y todo el ciclo se completa sin entrar en la edición.

### Rediseño · repartido entre v0.0.19 y v0.0.21

La referencia visual es el artefacto del plan: una sala con daemons, no una
lista con iconos.

**Base, hecha en v0.0.19**

- **Color:** pergamino de día, tinta de noche, con todos los roles
  definidos. `PaletteTest` comprueba el contraste y que nada caiga en el
  morado de Material.
- **Un color por voz**, en cara, controles y progreso.
- **Tipografía:** Grenze para nombres, títulos y todo lo que dice un daemon;
  Alegreya Sans para lo que dice la app. Incluidas en la APK (licencia OFL).
- **Today:** el panteón sentado arriba, caras grandes, la frase como
  protagonista y quests con casilla. Lo hecho se queda hasta medianoche y el
  daemon cierra el día. Sin contador de atención.
- **Página del daemon:** cara, nombre y sus palabras primero; después
  quests, boons y Scripture; la edición, al final.
- **Invocación:** el daemon toma forma mientras respondes, "Next" fijo y
  cuatro actos sugeridos en vez de 24 casillas.
- **Accesibilidad:** caras con etiqueta, selección con borde y marca,
  encabezados y filas que aguantan letra al doble.

**Acabado, hecho en v0.0.21** (salvo la prueba en teléfonos reales)

1. Cuatro momentos trabajados: completar, ganar un deseo, cerrar un pacto y
   la llegada de un daemon (la cara se dibuja sola). (L)
2. Caras que cambian con el ánimo: cerca, callado, contento. (M)
3. Selector de caras con 12 opciones claras y el resto tras "más". (S)
4. Icono de la app y pantalla de arranque con el mismo lenguaje. (S)
5. Prueba en teléfonos reales y con TalkBack. (M)

### Fase 4 · v0.1 — La relación (requiere decisiones) (hecha)

1. **Vínculo en vez de atención.** Etapas con nombre que no se pierden:
   desconocido, conocido, confidente, compañero, familia. Cada una abre
   comportamiento: recuerda, cambia de registro, habla de los otros. (L)
2. **Ausencia = tono.** Cercano, callado, distante. Al volver, una escena de
   reconciliación: retomarlo, hacerlo más pequeño o dejarlo descansar. (M)
3. **Consejo semanal.** Dos daemons comentan tu semana con hechos reales y
   eliges quién lidera la siguiente. Es la primera decisión de juego de
   verdad. (L)

### En paralelo · Escritura

1. Congelar los 200 archivos temáticos. No borrarlos todavía.
2. Biblia de voz, una página por arquetipo: qué quiere y qué teme, en qué se
   fija, sintaxis, léxico propio y prohibido, arco en cuatro etapas, cómo
   recuerda, cómo recibe tras una ausencia y líneas rojas por tema.
3. Unas 120–150 líneas por arquetipo: 40 % reaccionan a lo que haces, 25 %
   memoria, 15 % arco, 20 % reloj y calendario.
4. Prueba para cada línea: ¿su condición demuestra todo lo que afirma?, ¿se
   sabe quién habla sin ver el nombre?, ¿serviría igual en otro arquetipo?

| Antes | Después |
|---|---|
| "First tier reached — a month of real plates." | "Level one. I don't know your game yet, but I've seen you show up. I can coach that." |
| "Yesterday's yes still rotting. Say no today." | "New day, clean slate, same perimeter. I'm on the gate with you." |
| "Yesterday filed a missing-rest report on you." | "You were gone {daysAway} days. I told everyone you'd joined a circus. Don't correct me, just sit down." |

La última necesita guardar los días de ausencia.

### Lo que no haría ahora

Más líneas temáticas, más regiones o festivos, más caras, Hilt o
modularizar, ni ajustar los números del decaimiento antes de decidir si
sigue.

## 6. Decisiones tomadas

1. **Atención, niveles y decaimiento se sustituyen por vínculo** en v0.1.
   Los niveles 0–4 pasan a las cinco etapas, sin perder nada. Hasta entonces
   siguen funcionando, sin contador en Today.
2. **Cerrar un pacto concede un boon**, una vez por pacto (v0.0.20).
3. **La app vive en inglés**, con calendario de Barcelona.
