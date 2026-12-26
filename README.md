<div align="center">

<img src="images/banner.png" alt="Баннер FancyHolograms Fabric" width="100%"/>

# ✨ FancyHolograms для Fabric (Minecraft 26.3)

**Простой, лёгкий и быстрый мод на пакетные голограммы на базе Display-сущностей — полный 1:1 порт FancyHolograms 2.13.0 на Fabric 26.3.**

[![Minecraft](https://img.shields.io/badge/Minecraft-26.3-62B47A?style=for-the-badge&logo=minecraft&logoColor=white)](https://fabricmc.net/)
[![Fabric Loader](https://img.shields.io/badge/Fabric%20Loader-0.20.1+-DBD0B4?style=for-the-badge)](https://fabricmc.net/)
[![Fabric API](https://img.shields.io/badge/Fabric%20API-0.170.0+26.3-1E88E5?style=for-the-badge)](https://modrinth.com/mod/fabric-api)
[![Java](https://img.shields.io/badge/Java-25-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://adoptium.net/)
[![Лицензия](https://img.shields.io/badge/Лицензия-GPL--3.0-blue?style=for-the-badge)](LICENSE)

</div>

---

## 🌟 О моде

**FancyHolograms-Fabric** — это полноценный нативный порт плагина [FancyHolograms 2.13.0](https://github.com/FancyMcPlugins/FancyHolograms) на **Fabric** специально для **Minecraft 26.3** (необфусцированные классы Mojang, Java 25, Fabric Loom 1.20.2).

В отличие от обычных модов на голограммы, которые спавнят реальные сущности в мире, FancyHolograms отправляет **чистые клиентские пакеты Display-сущностей** (`TextDisplay`, `ItemDisplay`, `BlockDisplay`) напрямую игрокам:

- ⚡ **Нулевая нагрузка на мир** — голограммы не добавляются в чанки и не тикаются игровым движком.
- 🖥️ **Только серверная сторона** — игроки могут заходить с обычного ванильного клиента без установки мода (также работает в одиночной игре и по локальной сети!).
- 🎨 **Встроенное богатое форматирование текста** — полная поддержка тегов **MiniMessage** (`<red>`, `<#RRGGBB>`, `<gradient:#ff0000:#00ff00>`, `<rainbow>`, `<b>`, `<i>`, `<u>`, `<st>`, `<obf>`, `<click:...>`, `<hover:...>`) и **Legacy-кодов** (`&a`, `§l`, `&#RRGGBB`, `&x&R&R&G&G&B&B`).
- 🔄 **Динамические плейсхолдеры для каждого игрока** — встроенные плейсхолдеры (`%player_name%`, `%online%`, `%max_players%`, `%tps%`, `%mspt%`, `%ping%`, `%world%`, `%player_health%`, `%player_level%` и др.), а также автоматическая интеграция с **Text Placeholder API**, если мод установлен.
- 📁 **100% совместимость с `holograms.yml` из Paper** — используется точный формат FancyHolograms v2 (`config/fancyholograms/holograms.yml`), а названия миров Paper (`world`, `world_nether`, `world_the_end`) автоматически сопоставляются с измерениями Minecraft (`minecraft:overworld`, `minecraft:the_nether`, `minecraft:the_end`).
- 🔁 **Встроенный конвертер из DecentHolograms** — переносите готовые голограммы одной командой `/fancyholograms convert DecentHolograms *`.
- 🔐 **Нативный Fabric Permission API v1** — работает из коробки с LuckPerms и другими модами на права, с автоматическим откатом на права OP.
- 🌐 **Полный паритет с версией 2.13.0** — отслеживание загрузки мира клиентом, автообновление при смене языка клиента, кэширование текста на игрока, режимы видимости (`ALL`, `PERMISSION_REQUIRED`, `MANUAL`), флаг отключения для Bedrock/Floodgate-игроков и полноценный Developer Event API.

---

## 📸 Примеры работы

<div align="center">
  <img src="images/screenshots/example1.jpeg" width="48%" alt="Пример FancyHolograms 1"/>
  <img src="images/screenshots/example2.jpeg" width="48%" alt="Пример FancyHolograms 2"/>
  <br/>
  <img src="images/screenshots/example3.jpeg" width="48%" alt="Пример FancyHolograms 3"/>
  <img src="images/screenshots/example4.jpeg" width="48%" alt="Пример FancyHolograms 4"/>
</div>

---

## 📦 Установка

1. Установите **Minecraft 26.3** с **Fabric Loader 0.20.1+** и **Java 25**.
2. Установите **Fabric API** (`0.170.0+26.3` или новее).
3. Скачайте `FancyHolograms-Fabric-2.13.0+mc26.3.jar` со страницы [**Releases**](../../releases).
4. Поместите JAR-файл в папку `mods/` вашего сервера (или клиента) и запустите игру.
5. Конфигурация и данные голограмм сохраняются в папке `config/fancyholograms/`.

> Библиотека SnakeYAML уже встроена внутрь JAR-файла через Fabric Jar-in-Jar — никаких дополнительных библиотек устанавливать не нужно!

---

## ⌨️ Команды

### Основная команда: `/hologram`
**Алиасы:** `/holograms`, `/holo`, `/fholo`

| Команда | Описание |
| :--- | :--- |
| `/hologram help` | Показать список всех доступных команд |
| `/hologram list [страница]` | Список всех сохранённых голограмм с кликом для телепортации |
| `/hologram nearby <радиус>` | Найти все голограммы в указанном радиусе блоков |
| `/hologram info <имя>` | Показать подробную информацию о голограмме |
| `/hologram teleport <имя>` | Телепортироваться к голограмме |
| `/hologram create <text\|item\|block> <имя>` | Создать новую голограмму на вашей позиции |
| `/hologram remove <имя>` | Полностью удалить голограмму |
| `/hologram copy <имя> <новое_имя>` | Скопировать голограмму на вашу позицию |

### Редактирование: `/hologram edit <имя> ...`

| Категория | Подкоманда | Описание |
| :--- | :--- | :--- |
| **Позиция** | `moveHere` / `position` | Переместить голограмму на вашу текущую позицию |
| | `center` | Отцентрировать голограмму по центру блока (`x.5 / z.5`) |
| | `moveTo <x> <y> <z> [yaw] [pitch]` | Переместить на точные или относительные координаты (`~` — от голограммы, `~~` — от игрока) |
| | `rotate <градусы>` | Повернуть по горизонтали — yaw (поддерживает `~` и `~~`) |
| | `rotatepitch <градусы>` | Повернуть по вертикали — pitch (поддерживает `~` и `~~`) |
| **Отображение** | `billboard <fixed\|vertical\|horizontal\|center>` | Задать режим поворота к игроку (billboard) |
| | `scale <x> [y] [z]` | Изменить масштаб (одно число для всех осей или по каждой оси отдельно) |
| | `translate <x> [y] [z]` | Задать 3D-смещение отображения |
| | `shadowRadius <значение>` | Изменить радиус тени |
| | `shadowStrength <значение>` | Изменить насыщенность тени |
| | `brightness <block\|sky> <0-15>` | Переопределить уровень освещённости (блочный или небесный свет) |
| | `visibility <ALL\|PERMISSION_REQUIRED\|MANUAL>` | Настроить режим видимости голограммы |
| | `visibilityDistance <блоки>` | Задать дальность видимости (`<= 0` сбрасывает на значение по умолчанию) |
| **Текст** | `addLine <текст...>` | Добавить новую строку в конец |
| | `setLine <номер> <текст...>` | Заменить существующую строку (нумерация с 1) |
| | `removeLine <номер>` | Удалить строку по номеру (нумерация с 1) |
| | `insertBefore <номер> <текст...>` | Вставить строку перед указанной |
| | `insertAfter <номер> <текст...>` | Вставить строку после указанной |
| | `background <цвет\|transparent\|reset\|#RRGGBB\|#AARRGGBB>` | Изменить цвет фона текстовой голограммы |
| | `textShadow <true\|false>` | Включить или отключить тень у текста |
| | `textAlignment <center\|left\|right>` | Задать выравнивание текста |
| | `seeThrough <true\|false>` | Включить или отключить отображение текста сквозь блоки |
| | `updateTextInterval <never\|500\|5s\|1m>` | Задать интервал обновления плейсхолдеров |
| **Блок** | `block <id_блока>` | Задать отображаемый блок (`diamond_block`, `minecraft:oak_log`, `GRASS_BLOCK`) |
| **Предмет** | `item [id_предмета]` | Взять предмет из основной руки (со всеми компонентами) или задать по ID |

### Администрирование: `/fancyholograms`

| Команда | Описание |
| :--- | :--- |
| `/fancyholograms save` | Принудительно сохранить все голограммы на диск |
| `/fancyholograms reload` | Перезагрузить `config.yml` и все голограммы из `holograms.yml` |
| `/fancyholograms version` | Показать версию мода и количество загруженных голограмм |
| `/fancyholograms convert <конвертер> <цель> [аргументы...]` | Конвертировать голограммы (например, `DecentHolograms * --processIcons`) |

---

## ⚙️ Конфигурация

Файл автоматически создаётся по пути `config/fancyholograms/config.yml`:

```yaml
config_version: 1

saving:
  autosave:
    enabled: true
    interval: 15 # интервал автосохранения в минутах
  save_on_changed: true # сохранять сразу при изменении

logging:
  log_level: INFO
  log_on_world_load: true
  version_notifications: true

visibility_distance: 20 # дальность видимости по умолчанию (в блоках)
register_commands: true
update_visibility_interval: 100 # интервал проверки видимости (в тиках)
refresh_holograms_on_locale_change: true # обновлять при смене языка клиента

performance:
  hologram_update_interval_ms: 1000 # интервал отправки отложенных обновлений (мс)
  cache_hologram_text: true # кэширование отформатированного текста на игрока
```

---

## 🧩 Встроенные плейсхолдеры

Используйте их в любой текстовой голограмме (для обновления в реальном времени задайте `updateTextInterval 1s`):

| Плейсхолдер | Значение |
| :--- | :--- |
| `%player_name%` / `%player%` | Никнейм игрока |
| `%player_displayname%` | Отображаемое имя игрока |
| `%player_uuid%` | UUID игрока |
| `%player_world%` / `%world%` | Идентификатор текущего измерения |
| `%player_x%`, `%player_y%`, `%player_z%` | Координаты игрока |
| `%player_ping%` / `%ping%` | Пинг игрока (мс) |
| `%player_health%` / `%player_max_health%` | Текущее / максимальное здоровье |
| `%player_level%` | Уровень опыта игрока |
| `%online%` / `%server_online%` | Текущий онлайн сервера |
| `%max_players%` / `%server_max_players%` | Максимум слотов на сервере |
| `%tps%` / `%server_tps%` | TPS сервера |
| `%mspt%` / `%server_mspt%` | Среднее время тика (MSPT) |

*Если на сервере установлен **Text Placeholder API** (`placeholder-api`), его плейсхолдеры также подхватываются автоматически!*

---

## 👨‍💻 API для разработчиков

Другие Fabric-моды могут создавать, изменять и перехватывать события голограмм программно:

```java
import de.oliver.fancyholograms.api.FancyHologramsPlugin;
import de.oliver.fancyholograms.api.data.HologramLocation;
import de.oliver.fancyholograms.api.data.TextHologramData;
import de.oliver.fancyholograms.api.events.HologramCreateEvent;
import de.oliver.fancyholograms.api.hologram.Hologram;

// Создание голограммы через API
TextHologramData data = new TextHologramData("welcome", new HologramLocation("minecraft:overworld", 0, 80, 0));
data.setText(List.of("<gradient:#00c6ff:#0072ff><b>Добро пожаловать, %player_name%!</b></gradient>"));
data.setPersistent(false);

Hologram holo = FancyHologramsPlugin.get().getHologramManager().create(data);
FancyHologramsPlugin.get().getHologramManager().addHologram(holo);

// Подписка на события Fabric
HologramCreateEvent.EVENT.register(event -> {
    // Можно проинспектировать или отменить через event.setCancelled(true)
});
```

---

## 🛠️ Сборка из исходников

Требуется **Java 25**:

```bash
git clone https://github.com/phantom4ik-ui/FancyHolograms-Fabric.git
cd FancyHolograms-Fabric
./gradlew build
```

Готовые JAR-файлы появятся в папке `build/libs/`.

---

## 📜 Авторы и лицензия

- **Оригинальный плагин:** [FancyHolograms](https://github.com/FancyMcPlugins/FancyHolograms) от **Oliver (FancyInnovations)** — лицензия **GPL-3.0**.
- **Порт на Fabric 26.3:** [phantom4ik-ui](https://github.com/phantom4ik-ui).

Распространяется под лицензией [GNU General Public License v3.0](LICENSE).
