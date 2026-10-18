# RustCraft+ (v1.0.0)

**RustCraft+** es un plugin integral de clanes, asedios, mantenimiento y supervivencia estilo Rust, desarrollado desde cero con **Java 21** y la **Paper API 26.2** (build `134-stable`). 

Diseñado específicamente para servidores de alta exigencia que requieren máxima estabilidad y mínimo consumo de recursos, siendo 100% óptimo tanto para una **Raspberry Pi 4 de 4 GB** como para una máquina virtual dedicada en **Debian / Proxmox**.

---

## Características Principales

- **Cero lag en hilo principal:** Persistencia 100% asíncrona en SQLite con pool de conexiones HikariCP relocalizado. Ninguna operación de disco bloquea el tick del servidor.
- **Fundación por cofre central:** Los clanes se crean colocando un cofre de clan (*Clan Chest*) invulnerable que delimita el centro del territorio.
- **Protección y asedios tácticos:**
  - Los cofres de jugadores están protegidos contra enemigos mientras haya al menos un miembro conectado.
  - Los cofres son invulnerables a explosiones.
  - Los atacantes solo pueden colocar TNT en territorio protegido, con mecha extendida configurable.
  - Fatiga de minería pesada al picar bloques enemigos.
  - El **Huevo del Dragón** colocado en altura configurable (`Y >= 120`) concede inmunidad perpetua contra caducidad de mantenimiento mientras no sea robado.
- **Mantenimiento y valor del territorio:**
  - Ciclo de resupply periódico donde los clanes deben depositar recursos en su cofre para mantener la protección activa.
  - Comando `/clan needs` con desglose exacto de faltantes.
  - Cálculo de valor de territorio con precisión matemática en `BigDecimal` (sin pérdida de monedas por redondeo).
- **Guerras y niveles:**
  - Sistema de guerra `/clan war <clan>` con equilibrio de miembros, marcador de bajas y recompensas.
  - Subida de nivel y ampliación de radio de territorio para el ganador; descenso para el perdedor.
  - Algoritmos anti-abuso: bloqueo de fuego amigo, cooldown por víctima repetida y persistencia ante reinicios.
- **Estructuras procedurales con botín:**
  - 6 tipos de estructuras (*Watchtower*, *Bunker*, *Abandoned Camp*, *Radtown Outpost*, *Supply Depot*, *Crashed Heli*).
  - Generación progresiva al cargar chunks (sin picos de TPS ni sobrecarga de RAM).
  - Cofres comunes y avanzados con loot tables y tiempo de respawn.
- **Economía y objetos especiales:**
  - Compatibilidad total con Vault (tesorería de clan, impuestos periódicos, recompensas y botín de guerra).
  - 5 objetos especiales respaldados por `PersistentDataContainer` (PDC): *C4 Demoledor*, *Llave Avanzada*, *Estandarte de Clan*, *Reliquia Berserk* y *Núcleo del Dragón*.
  - Prevención de duplicación con UUIDs de instancia, protección contra tolvas y registro de actividad sospechosa.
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
1. Descarga el archivo compilado `rustcraft-plus-1.0.0.jar`.
2. Coloca el archivo en el directorio `plugins/` de tu servidor Paper.
3. (Opcional) Añade tus plugins complementarios preferidos: `Vault`, `PlaceholderAPI`, `dynmap`, `WorldEdit`.
4. Inicia el servidor para generar los archivos `config.yml` y `languages.yml`.
5. Ajusta las opciones a tu gusto y ejecuta `/rustcraft reload` para aplicar los cambios sin reiniciar.

---

## Comandos y Permisos

### Comandos de Clan (`/clan` o `/c`)

| Comando | Permiso Requerido | Rol Mínimo | Descripción |
| :--- | :--- | :--- | :--- |
| `/clan create <nombre> [tag]` | `rustcraft.clan.create` | Cualquiera | Crea un clan mirando directamente al cofre que será el centro. |
| `/clan invite <jugador>` | `rustcraft.clan.use` | Oficial | Invita a un jugador a formar parte del clan. |
| `/clan accept [clan]` | `rustcraft.clan.use` | Ninguno | Acepta una invitación pendiente. |
| `/clan deny [clan]` | `rustcraft.clan.use` | Ninguno | Rechaza una invitación pendiente. |
| `/clan leave` | `rustcraft.clan.use` | Miembro / Oficial | Abandona tu clan actual. |
| `/clan kick <jugador>` | `rustcraft.clan.use` | Oficial | Expulsa a un miembro de menor rango del clan. |
| `/clan lead <jugador>` | `rustcraft.clan.use` | Líder | Transfiere el liderazgo absoluto del clan a otro miembro. |
| `/clan movechest` | `rustcraft.clan.use` | Líder | Reubica el cofre central del clan mirando a un nuevo cofre. |
| `/clan tp` | `rustcraft.clan.use` | Miembro | Inicia teletransporte hacia el cofre del clan (5s de warmup). |
| `/clan members` | `rustcraft.clan.use` | Miembro | Muestra la lista de integrantes del clan con sus rangos. |
| `/clan info [clan]` | `rustcraft.clan.use` | Cualquiera | Despliega detalles, nivel, saldo, valor y miembros de un clan. |
| `/clan needs` | `rustcraft.clan.use` | Miembro | Detalla los recursos requeridos para el próximo ciclo de resupply. |
| `/clan war <clan>` | `rustcraft.clan.use` | Líder | Declara formalmente la guerra a un clan rival apto. |
| `/clan deposit <cantidad>` | `rustcraft.clan.deposit` | Miembro | Deposita dinero personal en la tesorería del clan. |
| `/clan withdraw <cantidad>` | `rustcraft.clan.withdraw` | Oficial | Retira fondos de la tesorería del clan. |
| `/clan bounty <jugador> <cant>` | `rustcraft.clan.bounty` | Cualquiera | Pone precio a la cabeza de un jugador objetivo. |
| `/clan chat [mensaje]` | `rustcraft.clan.use` | Miembro | Alterna entre chat de clan y global o envía un mensaje privado. |
| `/clan disband` | `rustcraft.clan.use` | Líder | Disuelve el clan permanentemente y libera el territorio. |

### Comandos de Administración (`/rustcraft` o `/rc`)

| Comando | Permiso Requerido | Descripción |
| :--- | :--- | :--- |
| `/rustcraft reload` | `rustcraft.admin` | Recarga en caliente `config.yml` y `languages.yml`, refrescando marcadores de Dynmap sin alterar datos en memoria. |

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
| `dynmap.enabled` | `true` | Habilita el dibujado automático de territorios en el mapa de Dynmap. |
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
- `%rustcraft_clan_level%`: Nivel actual del clan.
- `%rustcraft_clan_role%`: Rango del jugador en su clan (`LEADER`, `OFFICER`, `MEMBER`).
- `%rustcraft_clan_kills%`: Bajas o victorias acumuladas del clan en guerras.
- `%rustcraft_clan_balance%`: Saldo actual en la tesorería del clan (formato decimal).
- `%rustcraft_clan_value%`: Valor económico estimado de las pertenencias del clan.
- `%rustcraft_war_status%`: Estado de guerra (*"En Paz"* o *"En Guerra (<Enemigo>)"*).

---

## Compilación del Proyecto

Para compilar RustCraft+ desde el código fuente:

```bash
# Entrar a la carpeta del proyecto
cd rustcraft-plus

# Ejecutar tests automatizados con JUnit 5
./gradlew test

# Generar el artefacto sombreado final
./gradlew shadowJar
```

El archivo JAR final se creará en:
`rustcraft-plus/build/libs/rustcraft-plus-1.0.0.jar`
