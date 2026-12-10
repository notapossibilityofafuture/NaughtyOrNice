# notas del proyecto

## guía rápida: qué se puede cambiar

- **sí, se puede editar:** `src/main/resources/config.yml` para los ajustes del evento que ya tienen opción; `messages.yml` para los textos del juego; `trivia.yml` para preguntas; `rewards.yml` para premios y penalizaciones; y los archivos `.kt` si se quiere cambiar cómo funciona algo.
- **con cuidado:** cambia las preguntas y los premios de ejemplo antes del evento. revisa los nombres de las opciones en los `.yml`; no inventes claves nuevas si el código no las usa.
- **no cambiar solo por gusto:** las reglas confirmadas de votos, vidas, listas y protección están fijadas en el código y en pruebas. no se vuelven ajustables por añadir una opción al `.yml`.
- **no editar a mano:** los datos guardados en la base de datos `sqlite`. usa los comandos del plugin; los datos de sesión y de votación se guardan ahí.
- **no tocar como si fueran fuentes:** `build/`, los `.jar` generados y `.gradle/`. son resultados o archivos de trabajo de gradle.
- **licencia:** `LICENSE` usa polyform noncommercial 1.0.0. permite usos y cambios no comerciales; exige compartir el texto o su enlace y conservar el aviso `Copyright 2027 notapossibilityofafuture` al redistribuir. el uso comercial no está permitido por esta licencia.
- **antes de entregar:** ejecuta `.\gradlew.bat build`. esto compila el plugin, ejecuta las pruebas y genera el jar en `build/libs/`.

## fase 1: base

- listo: gradle con kotlin, plugin shadow, archivos de configuración y mensajes, base de datos sqlite con migraciones y comandos `/nn help`, `/nn reload` y `/nn status`.
- esta parte es estructura del plugin. para cambiar el comportamiento, busca la función concreta antes de tocarla.

## fase 2: juego principal

### vidas

- los ajustes de vidas están bajo `deaths.green|yellow|red`.
- verde pierde vida por cualquier muerte: jugador, criatura o entorno.
- amarillo y rojo solo pierden vida por una muerte atribuida a otro jugador.
- se usa la atribución de minecraft: si una criatura o una caída remata al jugador después de un golpe, puede contar como muerte pvp.
- estas son reglas fijas; para cambiarlas hay que editar `DeathRules` y sus pruebas, no solo el archivo de configuración.

### combate y protección

- prioridad de las reglas, de mayor a menor:
  1. quienes están en la lista buena son inmunes a todos.
  2. un jugador de la lista mala puede defenderse de quien le atacó durante la ventana configurada, por defecto 15 segundos.
  3. verde no inicia ataques; amarillo puede atacar a amarillo y rojo; rojo puede atacar a cualquiera.
  4. estar en la lista mala quita la protección de color, pero verde sigue sin poder iniciar ataques.
- la protección solo funciona después de `/nn start`; el estado se guarda en sqlite.
- `ProtectionRules` contiene reglas puras y probadas; `ProtectionManager` añade el estado del servidor.
- `CombatListener` reconoce golpes, proyectiles, explosiones, mascotas, fuego, pociones y cristales del end ligados a quien los golpeó recientemente.
- el tiempo de defensa solo empieza si el ataque sí hizo daño.
- límites actuales: no se puede atribuir al jugador la lava, el fuego, las trampas de agua, los bloques que caen, algunas explosiones, los carros con tnt ni los rayos. un jugador revivido sin conexión vuelve a supervivencia al entrar, si no es administrador.
- ojo: aunque la regla diga que cualquiera puede atacar a alguien de la lista mala, verde sigue sin poder empezar el ataque.

## fase 3.1: listas y votos

- la primera versión de listas quedó guardada como `NaughtyOrNice-v0.3.0-baseline.zip`; las reglas actuales reemplazaron esa versión.
- voto a la lista mala: quien vota debe estar vivo, tener derecho de voto y no haber votado antes. no puede votarse a sí mismo. no se puede elegir a alguien eliminado, rojo, de la lista buena o que ya esté en la lista mala.
- para ser elegido para la lista mala, el objetivo no debe estar en ninguna lista ni estar eliminado o rojo. no hace falta que haya contestado la trivia.
- rojo no puede entrar a la lista buena.
- al amanecer se quita de la lista mala a quien haya sobrevivido. la muerte también quita al jugador de la lista.
- estas reglas no son ajustes: `VoteRules`, `ListRules` y sus pruebas son el lugar para cambiarlas.
- opciones retiradas porque ya no representan reglas ajustables: `allow-self-vote`, `require-voting-rights`, `reset-rights-after-voting` y `removal.after-minutes`.
- la duración de los derechos puede configurarse con `naughty-list.voting-rights-expiry`: fin de la votación, amanecer o nunca.
- todavía conviene confirmar antes de cambiar cuándo abre y cierra el voto respecto de la trivia, y si un voto abierto debe cerrarse al amanecer.

## fase 4: sesiones, lista buena y mundos

- sesión actual: de 1 a 3; se guarda en la base de datos y se cambia con `/nn session [1-3]`.
- ajustes por sesión: sección `sessions` en `config.yml`; incluye si hay votación para cada lista. esto reemplaza `naughty-list.voting-enabled`.
- voto de la lista buena: se hace una vez en la sesión 2. votan quienes acertaron su trivia; entran las tres personas con más votos; los empates se resuelven al azar y rojo no puede entrar.
- los derechos de voto de la lista buena y de la lista mala se guardan por separado (`nice_voting_rights`, migración 3).
- solo puede haber una votación abierta a la vez. `/vote <player>` vota en la que esté abierta.
- `event.worlds` acepta patrones y exclusiones con `!`.
- `nice-list.allow-self-vote` está apagado por defecto. por ahora no se puede elegir para la lista buena a alguien de la lista mala.
- la lista buena dura hasta que un administrador quite a la persona. no está implementada la vida extra.
- pruebas: `NiceVoteRulesTest`, `VotingStartRulesTest`, `SessionProfileTest` y `WorldMatcherTest`.

## fase 5: noche y sueño

- la noche se guarda por etapas: marcha, reloj, campanadas, permiso para dormir, trivia y salida.
- la secuencia se detiene a medianoche, en el tick 18000. los tiempos y sonidos se ajustan en `config.yml`.
- se pueden reemplazar las campanadas con `night.chimes.custom-sound`.
- no se puede dormir antes de que terminen las campanadas y no se permite saltarse la noche mientras corre la secuencia.
- cuando todos los jugadores contados están en cama, se lanza `AllPlayersInBedEvent`; la trivia usa ese evento.
- al amanecer se ejecuta la limpieza de la lista mala.
- al reiniciar, se restaura la etapa. reiniciar durante las campanadas puede volver a iniciarlas.
- comandos de administración: `/nn night status|trigger|endtrivia|skip|reset`.
- `night.after-trivia` decide si se salta al amanecer o se libera la noche.
- solo cuenta la gente viva y conectada en el mundo configurado. alguien ausente o en otra dimensión puede detener la noche; usa `/nn night skip`.
- si el servidor arranca después de medianoche, no se retrocede el reloj para iniciar la secuencia.
- solo hay un mundo de noche (`night.world`); los demás siguen su ciclo normal. no se usan reglas de mundo porque sus nombres cambian entre versiones.
- pruebas: `NightRulesTest` y `NightModelsTest`.

## fase 6: trivia y muñecos de nieve malvados

- cuando todos están en cama, santa bot hace una pregunta a cada jugador vivo en los mundos del evento.
- se responde con `/answer <n|text>`. las opciones de selección múltiple se pueden pulsar en el chat.
- las preguntas dependen de la dificultad de la sesión, no se repiten hasta agotar la lista y las preguntas usadas se guardan.
- edita `trivia.yml` para cambiar las preguntas y `rewards.yml` para cambiar premios. el contenido incluido son ejemplos: reemplázalo por el contenido del evento.
- los premios dependen de la sesión. las respuestas incorrectas dan carbón. los derechos de voto se entregan solo si la sesión permite ese voto.
- trivia de la lista buena: `/nn trivia start nice`; acertar da derechos para votar por esa lista.
- si todos fallan la trivia nocturna, aparecen muñecos de nieve hostiles. su cantidad, salud, nombre y daño están en `config.yml`; su duración está en `despawn-after-seconds`.
- los muñecos buscan al jugador más cercano y se limpian al vencer el tiempo, con `/nn trivia snowmen clear` o al detectarlos después de reiniciar.
- el estado de la pregunta, respuestas, participantes, límite de tiempo y preguntas usadas sobrevive al reinicio. quien entra mientras la pregunta sigue abierta la recibe.
- comandos: `/nn trivia start [nightly|nice]|stop|next|status|snowmen spawn|clear`.
- `trivia.answer-timeout-seconds`: 0 significa esperar a todos; quien se queda sin tiempo cuenta como respuesta incorrecta.
- `rewards.yml` permite configurar `incorrect-penalty` para la trivia nocturna. está vacío por defecto; el daño y los efectos los decide quien organiza.
- por defecto, los muñecos no atacan a la lista buena (`evil-snowmen.attack-nice-list: false`). la inmunidad de la lista buena contra criaturas y el entorno no está resuelta; actualmente se aplica la protección pvp.
- la noche no espera a que derroten a los muñecos. un jugador ausente puede retener la trivia hasta que responda, se cumpla el tiempo o se use `/nn trivia stop`.
- los muñecos aparecen alrededor de jugadores del mundo `night.world`.
- pruebas: `TriviaRulesTest`, `QuestionPoolTest` y `ContentParsersTest`.

## fase 8: clima y nieve

- la tormenta se mantiene en los mundos de nieve con `snow.keep-storm`.
- un temporizador añade nieve en columnas aleatorias cerca de jugadores. solo revisa chunks ya cargados: no carga ni genera chunks nuevos.
- ocho capas forman un bloque de nieve.
- la nieve solo se pone en aire sobre bloques sólidos; no reemplaza construcciones. evita hielo, magma, líquidos y los biomas de `snow.dry-biomes`.
- límites configurables: `max-depth-blocks` por columna y `max-changes-per-step` para el servidor.
- la nieve no se derrite por fuentes de luz en esos mundos.
- velocidad por sesión: `sessions.<n>.snow-multiplier`; los valores actuales son 1.0, 1.0 y 2.0. el valor de la sesión 3 es provisional.
- comandos: `/nn snow toggle|status`. el interruptor se guarda en la base de datos.
- se pueden ajustar los números de acumulación y los biomas secos, pero prueba los cambios en el juego. la lista de biomas de aeroruins requiere revisar antes su datapack.
- la lluvia o nieve que se ve depende de la definición del bioma en el datapack. la nieve natural también cuenta para el límite de profundidad.
- no se usa un plugin de protección de regiones. la nieve solo se añade en aire, así que no rompe bloques existentes.
- pruebas: `SnowRulesTest` y `SessionProfileTest`.

## versión y compilación

- versión del plugin: `0.7.0`.
- compilación comprobada el 9 de diciembre de 2026 con `.\gradlew.bat build`: terminó bien y ejecutó las pruebas.
- el jar generado es `build/libs/NaughtyOrNice-0.7.0.jar`.
- shadow está en la versión `9.6.1`. la versión anterior fallaba al crear el jar con gradle 9.6.
- quedan avisos de funciones antiguas de paper y de metadatos kotlin repetidos. no impiden compilar.

## pendientes y siguientes fases

- fase 7: terminar el flujo de votos nocturnos; falta decidir cuándo abre y cuándo cierra.
- fase 9: invierno rojo y borde del nether; todavía por hacer.
- fase 10: preparar la entrega final.
- aeroruins: no determinado. después: revisar la compilación, etiquetas de mundos y configuración, perfil de invierno, recursos de sesión 2 y apariencia del nether.
- valores adoptados para el primer evento: dimensiones veil apagadas (`veil-dimensions: false`); apariencia del nether solo visual e incluye lava; invierno rojo usa atardecer del cliente, tormenta y efectos de rayos; NaughtyOrNice controla los cambios de sesión; el ajuste del borde del nether incluirá tamaño y duración.
