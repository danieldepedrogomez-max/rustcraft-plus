# Plan de Pruebas Manuales en Servidor Paper (`docs/testing.md`)

Este documento recoge los casos de prueba que dependen directamente del ciclo de vida y la API de Bukkit/Paper (`Player`, `World`, `Block`, `Inventory`, `Chunk`, `PersistentDataContainer`) y que, por arquitectura, no pueden ejecutarse mediante JUnit 5 sin un servidor Paper real en marcha.

---

## 1. Arranque sin Dependencias Opcionales (Prioridad 1 — Soft-Dependencies)
- **Objetivo:** Verificar que el aislamiento de `VaultHook` y `PlaceholderApiHook` evita `NoClassDefFoundError` cuando los plugins opcionales no están en `plugins/`.
- **Pasos:**
  1. Copiar únicamente `rustcraft-plus-1.0.0.jar` en la carpeta `plugins/` de un servidor Paper 26.2 limpio (sin Vault, sin WorldEdit, sin PlaceholderAPI, sin Dynmap).
  2. Arrancar el servidor.
- **Resultado esperado:**
  - El plugin carga con `[RustCraftPlus] RustCraft+ enabled successfully` y muestra avisos (`WARN`) indicando que Vault, WorldEdit y PlaceholderAPI no están presentes.
  - Ningún `NoClassDefFoundError` ni `ClassNotFoundException` aparece en consola.
  - Los comandos `/clan create`, `/clan info` y `/rustcraft reload` funcionan con normalidad.

---

## 2. Persistencia al Reiniciar y Cierre Limpio de SQLite (Prioridad 1 — Apagado y Hilos)
- **Objetivo:** Confirmar que `DatabaseManager` drena la cola FIFO (`SingleThreadExecutor`) antes de cerrar HikariCP en `onDisable` y que `PRAGMA foreign_keys = ON` elimina registros huérfanos.
- **Pasos:**
  1. Crear un clan mirando a un cofre o barril (`/clan create Espartanos ESP`), depositar dinero (`/clan deposit 500`) e invitar a un segundo jugador (`/clan invite Jugador2`, `/clan accept`).
  2. Ejecutar `/stop` inmediatamente después.
  3. Volver a arrancar el servidor y ejecutar `/clan info` y `/clan members`.
  4. Disolver el clan con `/clan disband` y comprobar con `sqlite3 plugins/RustCraftPlus/rustcraft.db "SELECT count(*) FROM rc_clan_members; SELECT count(*) FROM rc_territories;"` que ambas tablas quedan a `0`.
- **Resultado esperado:**
  - Todos los datos (tesorería, nivel, radio, timestamp de resupply, miembros y territorio) persisten tras `/stop`.
  - Al disolver el clan, el borrado en cascada limpia `rc_clan_members` y `rc_territories`.

---

## 3. Chat de Clan Asíncrono en Paper (Prioridad 1 — Seguridad de Hilos en `AsyncChatEvent`)
- **Objetivo:** Verificar que `ClanChatListener` filtra receptores en el chat global y envía mensajes privados de clan desde el hilo de red de Netty sin llamar a `Bukkit.getPlayer(UUID)`.
- **Pasos:**
  1. Con dos miembros del mismo clan conectados, activar `/clan chat` y escribir varios mensajes seguidos en el chat.
  2. Desactivar `/clan chat` y escribir en el chat global verificando el formato con etiqueta `[TAG]`.
- **Resultado esperado:**
  - Los mensajes llegan al instante a los miembros del clan y a la consola, sin `IllegalStateException: Asynchronous player lookup` ni advertencias de Paper Watchdog.

---

## 4. Anti-Duplicación de Objetos Especiales y Tolvas (Prioridad 1 — `SpecialItemService`)
- **Objetivo:** Confirmar que los objetos con `PersistentDataContainer` (`rc_special_type`, `rc_special_uuid`) no se apilan, no pasan por tolvas y no saturan el disco si quedan atascados en una tolva, además de destruirse si se clonan en creativo.
- **Pasos:**
  1. Entregarse un C4 (`/rustcraft give <jugador> c4`) y una Llave de Botín (`/rustcraft give <jugador> key`).
  2. Intentar apilar dos C4 en el inventario (deben mantenerse en stacks de tamaño máximo 1 con UUID distinto).
  3. En modo Creativo, clonar el C4 con el botón central del ratón (middle-click) y hacer clic sobre él en el inventario.
  4. Colocar un cofre sobre una tolva y meter un C4 dentro del cofre.
- **Resultado esperado:**
  - El clon con el mismo `rc_special_uuid` es eliminado automáticamente al interactuar con el inventario y se registra en `plugins/RustCraftPlus/suspicious-items.log`.
  - La tolva no absorbe el objeto especial y el archivo `suspicious-items.log` solo escribe de forma asíncrona un máximo de 1 línea cada 10 segundos (sin bloquear el hilo principal aunque la tolva intente moverlo cada 8 ticks).

---

## 5. Protección de Territorios, Expiración de Resupply y Huevo del Dragón (Prioridad 2)
- **Objetivo:** Comprobar que la protección se activa al crear el clan, se desactiva si vence el ciclo de mantenimiento y se vuelve indefinida con un Huevo de Dragón a `Y >= 120`.
- **Pasos:**
  1. Crear un clan mirando a un `CHEST` o `BARREL` y verificar con `/clan needs` que el territorio nace protegido durante el primer ciclo.
  2. Con un jugador enemigo:
     - Intentar abrir un cofre dentro del territorio (debe cancelarse mientras haya defensores online o si `require-online-member-to-protect-chests: false`).
     - Intentar colocar piedra o tierra (debe cancelarse).
     - Colocar TNT o usar un C4 Explosivo (debe encenderse con `tnt-fuse-ticks` y al explotar no debe destruir cofres ni el Cofre de Clan).
  3. Colocar un `DRAGON_EGG` en `Y >= 120` dentro del territorio, hacer clic derecho sobre él (no debe teletransportarse) y romperlo con un enemigo.
- **Resultado esperado:**
  - Se anuncia en el servidor la activación y pérdida de la protección indefinida, y el estado `dragon_egg_protected` se guarda en SQLite.

---

## 6. Guerras de Clanes, Anti-Alts por IP y Abandono por Disolución (Prioridad 2)
- **Objetivo:** Verificar el ciclo de guerra, bloqueo de multicuentas por IP y resolución automática si un clan se disuelve en mitad de la guerra.
- **Pasos:**
  1. Intentar declarar guerra (`/clan war <defensor>`) entre dos clanes que compartan un jugador con la misma IP conectada -> debe bloquearse con el mensaje `war-same-ip`.
  2. Con dos clanes de distinta IP (mínimo 2 miembros conectados), declarar guerra, verificar que los mensajes usan las traducciones de `languages.yml` (sin `[Missing string: ...]`) y que matar a un rival suma 1 kill, otorga recompensa de Vault y respeta el cooldown por víctima.
  3. Declarar otra guerra y hacer que el líder defensor ejecute `/clan disband` en mitad de la guerra.
- **Resultado esperado:**
  - Al disolverse el clan defensor, la guerra termina inmediatamente dando la victoria por abandono al clan atacante y subiéndole 1 nivel (con su nuevo radio de territorio).

---

## 7. Generación de Estructuras, Persistencia de Coordenadas y Recarga de Cofres de Botín (Prioridad 2)
- **Objetivo:** Confirmar que las estructuras respetan `min-chunk-distance` y `max-structures-per-region` tras reiniciar, y que los cofres de botín mantienen sus metadatos en el `PersistentDataContainer` del bloque.
- **Pasos:**
  1. Explorar chunks nuevos hasta generar una estructura (o revisar el log de estructuras generadas).
  2. Abrir el cofre de botín con una Llave de Botín (`/rustcraft give <jugador> key`).
  3. Reiniciar el servidor (`/stop` y arrancar) y volver a hacer clic en el cofre antes y después del tiempo `loot-refill-minutes`.
- **Resultado esperado:**
  - El cofre recuerda su tier y su temporizador de recarga tras el reinicio gracias al `PersistentDataContainer` del TileState (`Container`), y no se vuelven a generar estructuras duplicadas en la misma región.

---

## 8. Recarga en Caliente (`/rustcraft reload`) (Prioridad 2)
- **Objetivo:** Confirmar que `/rustcraft reload` recarga `config.yml`, `languages.yml`, `ResupplyService`, `WarService`, `EconomyService` y `StructureService` sin duplicar tareas programadas (`BukkitTask`).
- **Pasos:**
  1. Ejecutar `/rustcraft reload` 5 veces seguidas en consola o con un OP.
  2. Modificar un valor en `config.yml` (por ejemplo, `economy.bounties.min-amount`) y ejecutar `/rustcraft reload`.
- **Resultado esperado:**
  - El nuevo valor se aplica al instante y solo existe 1 tarea activa por servicio (comprobable mediante `/paper timings` o `spark`).

---

## 9. Interfaz Visual, GUIs, HUD y Efectos en Mundo (v1.1.0 — "Óxido y Neón")
- **Objetivo:** Verificar que las GUIs, el HUD, los hologramas, las partículas y los colores en Dynmap funcionan sin fallos, sin permitir extracción de ítems y sin generar lag.
- **Pasos:**
  1. **GUIs y Anti-Robo:**
     - Sin clan, ejecutar `/clan` -> comprobar que abre el menú *Sin Clan* con instrucciones e invitaciones pendientes.
     - Con clan, ejecutar `/clan` -> navegar por los 6 paneles (*Info*, *Miembros*, *Mantenimiento*, *Tesorería*, *Guerra*, *Ajustes*) y abrir el modal de confirmación.
     - Intentar extraer ítems de cualquier GUI con clic normal, shift-clic, teclas numéricas (1–9), tecla `F` (mano secundaria) y arrastre -> ningún ítem debe salir del menú.
     - En *Tesorería*, probar un depósito rápido y uno personalizado por chat (y escribir `cancel` para comprobar la cancelación).
     - En *Ajustes*, probar *Disolver Clan* escribiendo un nombre erróneo (debe cancelar) y luego el nombre exacto.
  2. **Mensajes Interactivos e Idiomas:**
     - Enviar `/clan invite <jugador>` y verificar que el receptor recibe `[✔ ACEPTAR]` y `[✖ RECHAZAR]` clicables con hover.
     - Probar `/clan help 1`, `/clan help 2`, `/clan help 3` usando los botones de navegación del pie.
     - Cambiar `language: "en"` en `config.yml`, ejecutar `/rustcraft reload` y comprobar `/clan info`, `/clan members`, `/clan needs` y `/clan help` íntegramente en inglés.
  3. **HUD (BossBar, ActionBar, Titles, Sonidos):**
     - Cruzar la frontera de territorio propio, neutral y en guerra -> comprobar ActionBar inmediata sin tirones.
     - Ejecutar `/clan tp` y verificar ActionBar con barra de progreso, ticks de sonido y anillo `PORTAL`.
     - Declarar una guerra y verificar BossBar roja exclusiva para participantes, parpadeo en el último minuto, Title inicial/final y ActionBar de baja.
     - Probar `/clan hud` para silenciar y reactivar los avisos propios.
  4. **Efectos en Mundo:**
     - Ejecutar `/clan border` (o desde *Mantenimiento* / *Ajustes*) -> comprobar partículas `DUST` del color del clan solo visibles para quien las pidió.
     - Acercarse al Cofre de Clan -> comprobar holograma `TextDisplay` (se actualiza al mover el cofre, desaparece al disolver o al apagar `ui.holograms: false` + `/rustcraft reload`).
     - Plantar un C4 (`/rustcraft give <jugador> c4`) -> verificar cuenta atrás flotante `4.0s → 0.0s`, pitido ascendente y humo/llamas.
     - Acercarse a una estructura generada -> comprobar ActionBar `☢ <Estructura> descubierto` solo la primera vez y partículas `END_ROD` en cofres avanzados llenos.
  5. **Dynmap y Placeholders:**
     - Con Dynmap activo, verificar color por clan, popup HTML, icono de Cofre de Clan, borde rojo al entrar en guerra y capa de estructuras.
     - Con PlaceholderAPI (`/papi parse me %rustcraft_upkeep_bar%`, `%rustcraft_territory_here%`, `%rustcraft_clan_color%`), comprobar que todos devuelven valores válidos.
- **Resultado esperado:**
  - Ningún ítem se duplica ni se extrae de las GUIs, todos los efectos responden a los toggles de `config.yml → ui:` tras `/rustcraft reload`, y `/paper timings` no muestra picos en `PlayerMoveEvent`.

---

## 10. Resource Pack Opcional, Bloques 3D (`ItemDisplay`), Iconos y Sonidos (v1.2.0)
- **Objetivo:** Verificar que los jugadores que aceptan el pack ven los 5 objetos especiales 16×16, los bloques 3D, los iconos bitmap y oyen los sonidos `.ogg`, mientras los jugadores que lo rechazan tienen una experiencia 100 % vanilla sin texturas rotas ni entidades visibles.
- **Pasos:**
  1. Subir `build/libs/rustcraft-plus-rp-1.2.0.zip` a una URL HTTPS directa (p. ej. GitHub Releases), copiar la URL y el contenido de `build/libs/rustcraft-plus-rp-1.2.0.sha1` en `config.yml → resource-pack:`, poner `enabled: true` y `required: false`, y ejecutar `/rustcraft reload`.
  2. Entrar con **Jugador A** y **aceptar** el pack:
     - Verificar mensaje `rp-loaded`.
     - Recibir los 5 objetos (`/rustcraft give <jugador> c4|key|banner|berserk|core`) -> comprobar texturas 16×16 y animaciones en C4, Berserk y Núcleo.
     - Comprobar que TNT normal, ganchos, estandartes rojos y papel vanilla **no** cambian de textura.
     - Mirar el Cofre de Clan -> verificar carcasa 3D *Tool Cupboard* con LED verde (protegido), rojo (vencido) o morado (Huevo del Dragón), y comprobar que se abre normalmente con clic derecho.
     - Acercarse a una estructura -> ver Caja Militar / Chatarra 3D sobre el cofre de botín; abrirlo -> oír `keycard.unlock` y ver desaparecer la carcasa 3D mientras está saqueado.
     - Plantar C4 -> ver bloque C4 3D siguiendo la TNT, oír `c4.plant` y `c4.beep` ascendente.
     - Declarar guerra -> oír `raid.siren` y ver el icono pixel-art de espadas en la BossBar.
  3. Entrar con **Jugador B** y **rechazar** el pack:
     - Verificar que NO es expulsado y recibe `rp-declined-optional`.
     - Comprobar junto al mismo Cofre de Clan, cofre de botín, C4 y guerra que NO ve ningún cubo morado/negro, NO ve `ItemDisplay` ni glifos `□`, y oye los sonidos vanilla.
     - Ejecutar `/clan pack` con Jugador B para aceptar el pack en caliente -> comprobar que los bloques 3D aparecen al instante sin reconectar.
  4. Ejecutar `/stop` -> comprobar que no quedan entidades `ItemDisplay` persistentes al volver a arrancar.
- **Resultado esperado:**
  - Convivencia limpia entre clientes con y sin pack, descarga instantánea (<50 KB) y cero entidades huérfanas tras reinicio.
