# Налаштування AI конфігурації в MongoDB

## Проблема
Помилка: `Cannot find active configuration for ID: 68c3c80febdd578875ce91aa`

## Рішення
Потрібно створити конфігурацію в колекції `aiConfigurations` з ID `68c3c80febdd578875ce91aa`.

## Варіанти створення

### Варіант 1: Через MongoDB Shell (mongosh)

```bash
mongosh <your_database_name>
```

Потім виконайте:

```javascript
db.aiConfigurations.insertOne({
    _id: "68c3c80febdd578875ce91aa",
    name: "Default AI Configuration",
    model: "OPENAI_GPT_o3_MINI",
    creativityLevel: "BALANCED",
    chatMemoryLimit: 25,
    chatMemoryExpirationInDays: 90,
    active: true,
    systemMessageTemplate: "You are a helpful AI assistant. Provide clear, accurate, and helpful responses.",
    parameters: {}
});
```

Або виконайте скрипт:
```bash
mongosh <your_database_name> mongodb-init-ai-configuration.js
```

### Варіант 2: Через MongoDB Compass

1. Відкрийте MongoDB Compass
2. Підключіться до вашої бази даних
3. Виберіть колекцію `aiConfigurations`
4. Натисніть "INSERT DOCUMENT"
5. Вставте JSON з файлу `mongodb-init-ai-configuration.json` або введіть вручну:

```json
{
  "_id": "68c3c80febdd578875ce91aa",
  "name": "Default AI Configuration",
  "model": "OPENAI_GPT_o3_MINI",
  "creativityLevel": "BALANCED",
  "chatMemoryLimit": 25,
  "chatMemoryExpirationInDays": 90,
  "active": true,
  "systemMessageTemplate": "You are a helpful AI assistant. Provide clear, accurate, and helpful responses.",
  "parameters": {}
}
```

### Варіант 3: Через API (якщо додаток запущений)

```bash
POST /api/v1/ai/crud/configuration/create
Content-Type: application/json

{
  "id": "68c3c80febdd578875ce91aa",
  "name": "Default AI Configuration",
  "model": "OPENAI_GPT_o3_MINI",
  "creativityLevel": "BALANCED",
  "chatMemoryLimit": 25,
  "chatMemoryExpirationInDays": 90,
  "active": true,
  "systemMessageTemplate": "You are a helpful AI assistant. Provide clear, accurate, and helpful responses."
}
```

## Поля конфігурації

- **id**: `68c3c80febdd578875ce91aa` (обов'язково, має відповідати ID з помилки)
- **name**: Назва конфігурації
- **model**: Модель AI (можливі значення: `OPENAI_GPT_o3`, `OPENAI_GPT_o3_MINI`, `OPENAI_GPT_4o`, `OPENAI_GPT_4o_MINI`, тощо)
- **creativityLevel**: Рівень креативності (`DETERMINISTIC`, `PRECISE`, `BALANCED`, `CREATIVE`)
- **chatMemoryLimit**: Ліміт повідомлень в пам'яті (мінімум 1)
- **chatMemoryExpirationInDays**: Термін зберігання пам'яті в днях (мінімум 1)
- **active**: `true` (обов'язково, щоб конфігурація була активною)
- **systemMessageTemplate**: Шаблон системного повідомлення для AI
- **parameters**: Додаткові параметри (може бути порожнім об'єктом `{}`)

### Adviser direct reply — шаблон user-повідомлення (`adviceDirect`)

Для ендпоінту прямої поради (`advice/direct`) текст **user**-повідомлення до моделі можна задати в `parameters`, ключ **`adviceDirectUserMessageTemplate`** (Apache Velocity).

Якщо ключ відсутній або порожній, використовується вбудований дефолт у коді (той самий зміст, що був раніше в `AdviserServiceImpl`).

Доступні змінні в шаблоні:

| Змінна | Опис |
|--------|------|
| `$purpose` | Ціль чату (enum `BotPurpose`, як рядок) |
| `$tone` | Тон (`AdviserTone`, як рядок) |
| `$toneLevel` | Рівень тону (1–5) |
| `$context` | Вільний контекст користувача |
| `$conversation` | Побудована історія діалогу (`You:` / `Her:`) |
| `$styleHint` | Підказка стилю від користувача |

Приклад оновлення документа в `mongosh` (підставте свій `_id` з `application-dev.yml` → `adviser-direct-reply-configuration-id`):

```javascript
db.aiConfigurations.updateOne(
  { _id: "69b6b056aeeefe89e8bbdf0e" },
  {
    $set: {
      "parameters.adviceDirectUserMessageTemplate":
        'Chat goal: $purpose\nTone: $tone level $toneLevel\nContext: $context\n\nConversation:\n$conversation\nstyleHint: "$styleHint"\n\nRespond with ONLY valid JSON in this exact shape: {"advices":["option1","option2","option3"]} — exactly three distinct reply options the user could send next (as the user / "You").'
    }
  }
)
```

Константа ключа в Java: `AIConfigurationParameterKeys.ADVICE_DIRECT_USER_MESSAGE_TEMPLATE`.

## Перевірка

Після створення перевірте:

```javascript
db.aiConfigurations.findOne({ _id: "68c3c80febdd578875ce91aa" })
```

Або через API:
```bash
GET /api/v1/ai/crud/configuration/findById/68c3c80febdd578875ce91aa
```
