# CustomModelData для ресурспака (Paper / Purpur 1.21.4+)

Плагин записывает модель через `ItemMeta#getCustomModelDataComponent()` → `setFloats(List.of((float) id))`.
То есть в ресурспаке 1.21.4+ используется **float index 0** (`index: 0` в `range_dispatch`).

## Сводная таблица

| ID | Предмет | Базовый материал | Путь кастомной модели в неймспейсе `vexlinetotems` |
|---:|---|---|---|
| 1001 | Тотем Жатвы (`HARVEST`) | `minecraft:totem_of_undying` | `assets/vexlinetotems/models/item/totem_harvest.json` |
| 1002 | Тотем Горна (`FORGE`) | `minecraft:totem_of_undying` | `assets/vexlinetotems/models/item/totem_forge.json` |
| 1003 | Тотем Котла (`CAULDRON`) | `minecraft:totem_of_undying` | `assets/vexlinetotems/models/item/totem_cauldron.json` |
| 1004 | Тотем Ветра (`WIND`) | `minecraft:totem_of_undying` | `assets/vexlinetotems/models/item/totem_wind.json` |
| 2001 | Книга Перерождения | `minecraft:enchanted_book` | `assets/vexlinetotems/models/item/rebirth_book.json` |
| 2002 | Осколок Души | `minecraft:amethyst_shard` | `assets/vexlinetotems/models/item/soul_shard.json` |
| 2003 | Эссенция Опыта | `minecraft:emerald` | `assets/vexlinetotems/models/item/experience_essence.json` |

Если меняете ID в `config.yml`, синхронно поменяйте `threshold` в JSON ресурспака.

## Пример `assets/minecraft/items/totem_of_undying.json` (формат 1.21.4+)

Этот файл определяет внешний вид предмета в зависимости от `custom_model_data[0]` и сохраняет стандартную модель тотема для обычного предмета без переопределения:

```json
{
  "model": {
    "type": "minecraft:range_dispatch",
    "property": "minecraft:custom_model_data",
    "index": 0,
    "fallback": {
      "type": "minecraft:model",
      "model": "minecraft:item/totem_of_undying"
    },
    "entries": [
      {
        "threshold": 1001.0,
        "model": { "type": "minecraft:model", "model": "vexlinetotems:item/totem_harvest" }
      },
      {
        "threshold": 1002.0,
        "model": { "type": "minecraft:model", "model": "vexlinetotems:item/totem_forge" }
      },
      {
        "threshold": 1003.0,
        "model": { "type": "minecraft:model", "model": "vexlinetotems:item/totem_cauldron" }
      },
      {
        "threshold": 1004.0,
        "model": { "type": "minecraft:model", "model": "vexlinetotems:item/totem_wind" }
      }
    ]
  }
}
```

Для остальных четырёх предметов создайте аналогичные файлы в папке `assets/minecraft/items/`:

- `enchanted_book.json` — запись `threshold: 2001.0` → `vexlinetotems:item/rebirth_book` (для `ENCHANTED_BOOK` fallback лучше оставить стандартную модель `minecraft:item/enchanted_book`; на блестящем предмете при желании скройте глиттер на стороне модели/текстур);
- `amethyst_shard.json` — `threshold: 2002.0` → `vexlinetotems:item/soul_shard`;
- `emerald.json` — `threshold: 2003.0` → `vexlinetotems:item/experience_essence`.

## Пример кастомной модели `assets/vexlinetotems/models/item/totem_harvest.json`

```json
{
  "parent": "minecraft:item/handheld",
  "textures": {
    "layer0": "vexlinetotems:item/totem_harvest"
  }
}
```

Текстура в таком случае лежит по пути:

```text
assets/vexlinetotems/textures/item/totem_harvest.png
```

`pack_format` подберите под вашу точную версию клиента 1.21.4+ (для 1.21.4 — `46`). В пак включите `pack.mcmeta` с `description` и нужным `pack_format`.
