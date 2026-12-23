# RustCraft+ (v0.9.0-SNAPSHOT — Pre-Release Completo estilo Rust)

**RustCraft+** es un plugin integral de clanes, asedios, mantenimiento y supervivencia estilo Rust, desarrollado desde cero con **Java 21** y la **Paper API 26.2** (build `134-stable`). 

Diseñado específicamente para servidores de alta exigencia que requieren máxima estabilidad y mínimo consumo de recursos, siendo 100% óptimo tanto para una **Raspberry Pi 4 de 4 GB** como para una máquina virtual dedicada en **Debian / Proxmox**.

---

## Características Principales

- **Cero lag en hilo principal:** Persistencia 100% asíncrona en SQLite con pool de conexiones HikariCP relocalizado. Ninguna operación de disco bloquea el tick del servidor.
- **Fundación por barril central (Tool Cupboard):** Los clanes se crean colocando un barril de clan invulnerable que delimita el centro del territorio (sin tapa que sobresalga del modelo 3D).
- **Protección estilo Rust y candados:**
  - Los cofres sin candado dentro de territorio protegido **pueden abrirse por enemigos** (como en Rust), obligando a esconderlos o asegurarlos con un **Candado Blindado (`CLAN_LOCK`)** con modelo 3D.
  - El barril central del clan es solo para miembros e invulnerable a explosiones.
  - Los atacantes solo pueden colocar TNT/C4 en territorio protegido, con mecha extendida configurable (+ bono del árbol de mejoras). El C4 vuela candados en un radio de 3.5 bloques.
  - Fatiga de minería pesada al picar bloques enemigos.
  - El **Huevo del Dragón** colocado en altura configurable (`Y >= 120`) concede inmunidad perpetua contra caducidad de mantenimiento mientras no sea robado.
- **Mantenimiento dinámico real de base:**
  - El coste por ciclo se calcula dinámicamente en función de los bloques construidos (madera, piedra, metal reforzado) y contenedores dentro del territorio.
  - El tiempo total de protección se calcula al instante sobre **todos los materiales almacenados dentro del Barril de Clan** (varios ciclos/días), recalculándose al cerrar el barril o al golpearlo con el **Martillo de Clan**.
- **Niveles progresivos, XP y Árbol de Mejoras:**
  - Curva progresiva de XP (nivel 1→2 rápido con 100 XP; niveles 2→10 cada vez más exigentes hasta 30.000 XP).
  - Subir de nivel otorga **Puntos de Clan** para desbloquear mejoras con prerrequisitos en `/clan upgrades` (*Expansión Territorial*, *Eficiencia Logística*, *Exención Fiscal*, *Muros Fortificados*, *Veteranos de Guerra*, *Capacidad del Clan* y *Teletransporte Rápido*).
- **Gestión interna del clan (Roles, Tareas, Anuncios y Reglas):**
  - **Roles personalizados (`/clan roles`):** crea, edita y asigna roles con 14 permisos granulares.
  - **Tablón de tareas (`/clan tasks`):** encargos con o sin recompensa económica, reclamo multi-miembro y revisión opcional por líder/oficial antes de pagar.
  - **Anuncios y reglas (`/clan board`):** comunicados fijables que se muestran al entrar y normas internas numeradas.
- **Tienda del clan (`/clan shop`):**
  - Mercado dinámico de materiales (compra/venta con tendencia `▲`/`▼`) + Armería Táctica con los objetos especiales desbloqueables según nivel del clan.
- **11 objetos especiales con arte 16×16 y modelos 3D:**
  - *C4 Explosivo*, *Tarjeta Militar Avanzada*, *Estandarte Sagrado*, *Reliquia del Berserk* (pasiva persistente en mano/secundaria + reactiva en barra rápida), *Núcleo del Dragón*, *Jeringa Médica*, *Bengala de Airdrop* (evento global con BossBar), *Mina Terrestre*, *Radar de Raideo*, *Martillo de Clan* y *Candado Blindado*.
- **Interfaz visual nativa (100 % vanilla, sin mods):**
  - Menús GUI interactivos en `/clan` (Info, Miembros, Mantenimiento, Tesorería, Guerra y Ajustes) con protección anti-duplicación y confirmación de acciones críticas.
  - Mensajes en **Adventure MiniMessage** con paleta *Rust & Neon*, invitaciones clicables, ayuda paginada `/clan help` y barras de progreso `██░░`.
  - **HUD en tiempo real:** BossBar de guerra exclusiva para participantes, ActionBar al cruzar fronteras (índice espacial O(1) por chunk), warmup visual de `/clan tp`, Titles y sonidos configurables.
  - **Efectos en el mundo:** partículas de frontera por jugador (`/clan border`), hologramas `TextDisplay` no persistentes sobre el Cofre de Clan, cuenta atrás flotante del C4 con pitido ascendente y partículas ambientales en cofres de botín.
  - Cada módulo visual puede activarse o desactivarse en `config.yml → ui:` para adaptarse a hardware modesto (Raspberry Pi 4).
- **Resource Pack oficial opcional (`rustcraft-plus-rp-0.9.0-SNAPSHOT.zip`):**
  - Texturas 16×16 (algunas animadas) para los **11 objetos especiales** mediante `CustomModelData` (quien rechace el pack sigue viendo los ítems vanilla sin cuadros morado/negro).
  - Modelos 3D per-player (`ItemDisplay` no persistentes) sobre el Barril de Clan (LED verde/rojo/morado), cofres de botín (caja militar/chatarra), C4 plantado, Candado Blindado 3D y Mina Terrestre 3D.
  - 6 iconos pixel-art para el HUD y 6 sonidos Ogg Vorbis (`raid.siren`, `c4.beep`, `c4.plant`, `keycard.unlock`, `radar.ping`, `lock.click`), con fallback vanilla automático.
- **Integraciones opcionales (Soft-Dependencies):**
  - **Vault:** Tesorería de clan y cobro de impuestos territoriales.
  - **PlaceholderAPI:** Variables de clan, nivel, bajas, valor y estado de guerra.
  - **Dynmap:** Cuadrantes de territorio dibujados automáticamente en el mapa web en tiempo real.
  - **WorldEdit:** Generación de estructuras vía schematics (con fallback procedural si no está instalado).

---

## Instalación y Requisitos

### Requisitos del Sistema
- **Java:** Java 21 (LTS) o superior.
- **Servidor:** PaperMC 26.2 (o forks modernos basados en Paper 1.21+ / 26.2).
- **Memoria RAM:** Desde 2 GB asignados (ideal para Raspberry Pi 4 de 4 GB o Debian VM).

### Paso a Paso
1. Descarga el archivo compilado `rustcraft-plus-0.9.0-SNAPSHOT.jar`.
2. Coloca el archivo en el directorio `plugins/` de tu servidor Paper.
3. (Opcional) Añade tus plugins complementarios preferidos: `Vault`, `PlaceholderAPI`, `dynmap`, `WorldEdit`.
4. Inicia el servidor para generar los archivos `config.yml` y `languages.yml`.
5. Ajusta las opciones a tu gusto y ejecuta `/rustcraft reload` para aplicar los cambios sin reiniciar.

---

## Comandos y Permisos

### Comandos de Clan (`/clan` o `/c`)

| Comando | Permiso Requerido | Rol Mínimo | Descripción |
| :--- | :--- | :--- | :--- |
| `/clan` o `/clan menu` | `rustcraft.clan.use` | Cualquiera | Abre el panel visual interactivo del clan (o menú de invitaciones si no tienes clan). |
| `/clan help [pág]` | `rustcraft.clan.use` | Cualquiera | Muestra la ayuda paginada interactiva con hover de permisos y autocompletado. |
| `/clan border` | `rustcraft.clan.use` | Miembro | Dibuja la frontera de tu territorio con partículas visibles solo para ti durante 10 s. |
| `/clan hud` | `rustcraft.clan.use` | Cualquiera | Silencia o reactiva tus avisos personales de HUD (BossBar, ActionBar y Titles). |
| `/clan pack` | `rustcraft.clan.use` | Cualquiera | Solicita o recarga el pack de texturas opcional del servidor. |
| `/clan create <nombre> [tag]` | `rustcraft.clan.create` | Cualquiera | Crea un clan mirando directamente al barril que será el centro. |
| `/clan invite <jugador>` | `rustcraft.clan.use` | Oficial | Invita a un jugador a formar parte del clan. |
| `/clan accept [clan]` | `rustcraft.clan.use` | Ninguno | Acepta una invitación pendiente. |
| `/clan deny [clan]` | `rustcraft.clan.use` | Ninguno | Rechaza una invitación pendiente. |
| `/clan leave` | `rustcraft.clan.use` | Miembro / Oficial | Abandona tu clan actual. |
| `/clan kick <jugador>` | `rustcraft.clan.use` | Oficial | Expulsa a un miembro de menor rango del clan. |
| `/clan lead <jugador>` | `rustcraft.clan.use` | Líder | Transfiere el liderazgo absoluto del clan a otro miembro. |
| `/clan movechest` | `rustcraft.clan.use` | Líder | Reubica el centro del clan mirando a un nuevo barril. |
| `/clan tp` | `rustcraft.clan.use` | Miembro | Inicia teletransporte hacia el cofre del clan (5s de warmup). |
| `/clan members` | `rustcraft.clan.use` | Miembro | Muestra la lista de integrantes del clan con sus rangos. |
| `/clan info [clan]` | `rustcraft.clan.use` | Cualquiera | Despliega detalles, nivel, saldo, valor y miembros de un clan. |
| `/clan needs` | `rustcraft.clan.use` | Miembro | Detalla los recursos requeridos para el próximo ciclo de resupply. |
| `/clan war <clan>` | `rustcraft.clan.use` | Líder | Declara formalmente la guerra a un clan rival apto. |
| `/clan deposit <cantidad>` | `rustcraft.clan.deposit` | Miembro | Deposita dinero personal en la tesorería del clan. |
| `/clan withdraw <cantidad>` | `rustcraft.clan.withdraw` | Oficial | Retira fondos de la tesorería del clan. |
| `/clan bounty <jugador> <cant>` | `rustcraft.clan.bounty` | Cualquiera | Pone precio a la cabeza de un jugador objetivo. |
| `/clan chat [mensaje]` | `rustcraft.clan.use` | Miembro | Alterna entre chat de clan y global o envía un mensaje privado. |
| `/clan shop` | `rustcraft.clan.use` | Miembro | Abre la Tienda del Clan (Mercado dinámico + Armería Táctica). |
| `/clan upgrades` | `rustcraft.clan.use` | Miembro | Abre el Árbol de Mejoras del Clan para gastar Puntos de Clan. |
| `/clan roles` | `rustcraft.clan.use` | Miembro | Gestiona roles personalizados y sus 14 permisos internos. |
| `/clan tasks` | `rustcraft.clan.use` | Miembro | Abre el tablón de encargos/tareas del clan con recompensas y revisión. |
| `/clan board` | `rustcraft.clan.use` | Miembro | Abre el tablón de anuncios fijables y reglas internas del clan. |
| `/clan disband` | `rustcraft.clan.use` | Líder | Disuelve el clan permanentemente y libera el territorio. |

### Comandos de Administración (`/rustcraft` o `/rc`)

| Comando | Permiso Requerido | Descripción |
| :--- | :--- | :--- |
| `/rustcraft reload` | `rustcraft.admin` | Recarga en caliente `config.yml`, `languages.yml`, Resource Pack, hologramas y Dynmap. |
| `/rustcraft give <jugador> <item>` | `rustcraft.admin` | Entrega cualquiera de los 11 objetos especiales (`c4`, `key`, `banner`, `berserk`, `core`, `syringe`, `flare`, `landmine`, `radar`, `hammer`, `lock`). |
| `/rustcraft structure spawn <tipo>` | `rustcraft.admin` | Genera al instante una estructura delante de ti (`watchtower`, `bunker`, `abandoned_camp`, `radtown_outpost`, `supply_depot`, `crashed_heli`). |
| `/rustcraft structure list` | `rustcraft.admin` | Lista las estructuras generadas en el mundo con botón clicable `[TP]`. |
| `/rustcraft structure tp <#|tipo>` | `rustcraft.admin` | Te teletransporta a la estructura por número o por tipo. |
| `/rustcraft xp <clan> <cantidad>` | `rustcraft.admin` | Otorga experiencia directa a un clan para probar niveles y puntos. |
| `/rustcraft stats` | `rustcraft.admin` | Muestra diagnóstico local en vivo (clanes, candados, minas, bounties, schematics y RAM). |

---

## Tabla de Configuración (`config.yml`)

| Clave | Valor por Defecto | Explicación |
| :--- | :--- | :--- |
| `language` | `"es"` | Idioma de los mensajes (`"es"` para español, `"en"` para inglés). |
| `clan.min-name-length` | `3` | Longitud mínima del nombre del clan. |
| `clan.max-name-length` | `16` | Longitud máxima del nombre del clan. |
| `clan.max-members` | `10` | Límite de miembros permitidos por clan. |
| `clan.invite-timeout-seconds` | `60` | Tiempo de expiración de una invitación en segundos. |
| `clan.tp-warmup-seconds` | `5` | Tiempo de espera inmóvil antes de ejecutar `/clan tp`. |
| `territory.min-distance-between-clans` | `10` | Espacio libre obligatorio entre dos fronteras de clanes. |
| `territory.radius-per-level` | `1: 20, 2: 30, ...` | Radio del territorio (área cuadrada) según el nivel del clan. |
| `protection.offline-raid-allowed` | `false` | Si es `false`, los enemigos no pueden abrir cofres si no hay miembros conectados. |
| `protection.tnt-fuse-ticks` | `100` | Ticks antes de detonar la TNT colocada por enemigos (100 ticks = 5s). |
| `protection.slow-dig-amplifier` | `2` | Nivel de fatiga minera aplicada al intentar picar en territorio ajeno. |
| `protection.dragon-egg-min-y` | `120` | Altura Y mínima para colocar el Huevo de Dragón de protección perpetua. |
| `resupply.cycle-seconds` | `1200` | Duración del ciclo de mantenimiento (1200s = 20 min = 1 día Minecraft). |
| `resupply.require-activity-previous-cycle` | `true` | Si es `true`, no consume suministros si ningún miembro jugó el ciclo previo. |
| `resupply.required-items` | `IRON_INGOT: 5, ...` | Lista y cantidad de materiales requeridos en el cofre por ciclo. |
| `war.min-members-difference` | `2` | Diferencia máxima de miembros permitida para declarar una guerra justa. |
| `war.duration-seconds` | `1800` | Duración de una guerra activa en segundos (30 minutos). |
| `war.kill-cooldown-seconds` | `300` | Tiempo de enfriamiento para no contar asesinatos repetidos a la misma víctima. |
| `economy.territory-tax-rate` | `0.05` | Porcentaje sobre el valor del territorio cobrado por ciclo (5%). |
| `economy.kill-reward` | `100.0` | Dinero otorgado a la tesorería del clan por baja enemiga en guerra. |
| `economy.war-plunder-percentage` | `0.25` | Porcentaje de la tesorería del clan vencido saqueado por el vencedor (25%). |
| `structures.min-distance-chunks` | `16` | Distancia mínima en chunks entre estructuras procedurales. |
| `structures.max-structures-per-region` | `10` | Límite máximo de estructuras por región para proteger la memoria RAM. |
| `structures.common-chest-respawn-seconds` | `300` | Tiempo de respawn de botín para cofres comunes (5 minutos). |
| `structures.advanced-chest-respawn-seconds` | `900` | Tiempo de respawn de botín para cofres avanzados (15 minutos). |
| `ui.gui-enabled` | `true` | Abre la GUI interactiva al ejecutar `/clan` sin argumentos. |
| `ui.bossbar-war` | `true` | Muestra la BossBar de marcador y tiempo durante guerras activas. |
| `ui.actionbar-territory` | `true` | Muestra ActionBar al entrar o salir de un territorio de clan. |
| `ui.titles` | `true` | Muestra Titles en guerras, subidas de nivel, vencimiento y Huevo del Dragón. |
| `ui.holograms` | `true` | Muestra hologramas `TextDisplay` flotantes sobre los Cofres de Clan. |
| `ui.particles.enabled` | `true` | Activa partículas de frontera, TP, C4, cofres de botín y objetos especiales. |
| `ui.particles.density` | `0.5` | Densidad de partículas (`0.1`–`1.0`); reducir en Raspberry Pi. |
| `ui.particles.view-distance` | `48` | Distancia máxima en bloques para renderizar partículas de frontera. |
| `ui.sounds.<evento>` | varios | Sonido, volumen y tono por evento (`sound: "none"` para silenciar). |
| `ui.palette.<token>` | hex | Colores semánticos de la paleta (`rust`, `metal`, `rad`, `warn`, `blood`, `relic`, `money`). |
| `resource-pack.enabled` | `false` | Activa el envío automático del Resource Pack al entrar (requiere `url` y `sha1`). |
| `resource-pack.required` | `false` | `false` = opcional con fallback vanilla; `true` = obligatorio. |
| `resource-pack.url` | `""` | Enlace HTTPS directo a `rustcraft-plus-rp-1.2.0.zip` (p. ej. GitHub Releases). |
| `resource-pack.sha1` | `""` | Hash SHA-1 de 40 caracteres generado en `build/libs/rustcraft-plus-rp-1.2.0.sha1`. |
| `resource-pack.custom-block-models` | `true` | Muestra modelos 3D `ItemDisplay` en Cofre de Clan, cofres de botín y C4 para jugadores con pack. |
| `resource-pack.custom-sounds` | `true` | Reproduce sonidos `rustcraft:*` para jugadores con pack (vanilla para el resto). |
| `resource-pack.custom-font-icons` | `true` | Usa iconos bitmap 16×16 en HUD para jugadores con pack (Unicode para el resto). |
| `dynmap.enabled` | `true` | Habilita el dibujado automático de territorios en el mapa de Dynmap. |
| `dynmap.show-structures` | `true` | Muestra una capa adicional con las estructuras procedurales en Dynmap. |
| `metrics.enabled` | `false` | Envío de telemetría y métricas anónimas. |

---

## Guía de Migración desde RustCraft (Spigot)

Si vienes de utilizar **RustCraft (Valenwe)** en Spigot, **RustCraft+** ofrece una experiencia compatible en comandos pero con un motor interno completamente reimplementado, moderno y de alto rendimiento.

| Característica / Comando | RustCraft Original (Spigot) | RustCraft+ (Paper 26.2 / Java 21) |
| :--- | :--- | :--- |
| **Comando base** | `/clan` | `/clan` (Mismos comandos principales, 100% familiar). |
| **Persistencia** | Guardado síncrono en archivos YAML periódicos (causa tirones/lag). | Base de datos SQLite con conexión por HikariCP y escrituras 100% asíncronas. |
| **Arquitectura de protección** | Dispersa en múltiples listeners con comparaciones de texto. | `ProtectionService` unificado y objetos seguros con `PersistentDataContainer`. |
| **Compatibilidad de versiones** | Diseñado para Spigot 1.12 - 1.16 antiguo. | Diseñado nativamente para Paper 26.2 y Java 21 con compatibilidad moderna. |
| **Rendimiento en Raspberry Pi** | Alta sobrecarga de I/O en microSD. | Optimizado con pooling, consultas compiladas y cero llamadas síncronas de disco. |
| **Economía** | Moneda propia o dependencias rígidas. | Integración nativa con Vault y mercado dinámico estabilizado con límites estrictos. |
| **Estructuras** | Carga masiva dependiente de WorldEdit. | Generador procedural independiente y asíncrono con salvaguarda de memoria RAM. |
| **Placeholders y Mapa** | Limitados o hardcodeados. | Expansión PlaceholderAPI y soporte Dynmap desacoplado sin fallos por versión. |

---

## Variables de PlaceholderAPI

Al instalar **PlaceholderAPI**, las siguientes variables quedan disponibles automáticamente para scoreboards, chat, tablist o menús:

- `%rustcraft_clan%`: Nombre del clan del jugador (o *"Sin Clan"*).
- `%rustcraft_clan_tag%`: Etiqueta del clan.
- `%rustcraft_clan_level%`: Nivel actual del clan (`1`–`10`).
- `%rustcraft_clan_xp%` / `%rustcraft_clan_next_xp%`: Experiencia actual y XP requerida para el siguiente nivel.
- `%rustcraft_clan_points%`: Puntos de Clan disponibles para el árbol de mejoras.
- `%rustcraft_clan_role%`: Nombre del rol del jugador (rol personalizado si tiene asignado, o rango base).
- `%rustcraft_clan_upkeep_cycles%` / `%rustcraft_clan_base_blocks%`: Ciclos cubiertos en el barril y bloques construidos escaneados.
- `%rustcraft_clan_kills%`: Bajas o victorias acumuladas del clan en guerras.
- `%rustcraft_clan_balance%`: Saldo actual en la tesorería del clan (formato decimal).
- `%rustcraft_clan_value%`: Valor económico estimado de las pertenencias del clan.
- `%rustcraft_clan_color%`: Color hexadecimal determinista del clan (`#RRGGBB`).
- `%rustcraft_clan_online%`: Número de miembros del clan conectados actualmente.
- `%rustcraft_war_status%`: Estado de guerra (*"En Paz"* o *"En Guerra (<Enemigo>)"*).
- `%rustcraft_war_time_left%`: Tiempo restante de la guerra activa.
- `%rustcraft_war_score%`: Marcador de la guerra activa (`ATK - DEF`).
- `%rustcraft_territory_here%`: Clan propietario del territorio donde está el jugador (o *"Tierra salvaje"*).
- `%rustcraft_upkeep_time_left%`: Tiempo restante de mantenimiento (`∞` con Huevo del Dragón).
- `%rustcraft_upkeep_bar%`: Barra visual de mantenimiento (`██████░░░░ 60%`).

---

## Compilación del Proyecto

Para compilar RustCraft+ desde el código fuente:

```bash
# Entrar a la carpeta del proyecto
cd rustcraft-plus

# Ejecutar tests automatizados con JUnit 5
./gradlew test

# Generar plugin JAR + Resource Pack ZIP y SHA-1
./gradlew build
```

Los artefactos finales se crearán en:
- Plugin: `rustcraft-plus/build/libs/rustcraft-plus-0.9.0-SNAPSHOT.jar`
- Resource Pack: `rustcraft-plus/build/libs/rustcraft-plus-rp-0.9.0-SNAPSHOT.zip`
- SHA-1: `rustcraft-plus/build/libs/rustcraft-plus-rp-0.9.0-SNAPSHOT.sha1`
