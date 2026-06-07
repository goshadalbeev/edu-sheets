# EduSheets

Веб-приложение для автоматизации академических ведомостей с экспортом в Google Таблицы.

Преподаватель конструирует шаблон ведомости (занятия, контрольные, итоговые оценки), привязывает дисциплину к группам студентов — и получает готовую Google Таблицу с формулами, валидацией и защитой ячеек.

---

## Содержание

- [Стек технологий](#стек-технологий)
- [Архитектура](#архитектура)
- [Быстрый старт](#быстрый-старт)
- [Переменные окружения](#переменные-окружения)
- [Структура проекта](#структура-проекта)
- [Ключевые механизмы](#ключевые-механизмы)
  - [Системные шаблоны через REST](#системные-шаблоны-через-rest)
- [API](#api)

---

## Стек технологий

### Backend

| Технология | Версия | Назначение |
|---|---|---|
| Kotlin | 1.9.25 | Основной язык всех трёх бэкенд-сервисов |
| Java | 21 | JVM runtime (virtual threads, pattern matching) |
| Spring Boot | 3.5 | Фреймворк (Web, JPA, Security, Validation, Kafka) |
| PostgreSQL | 16 | Два изолированных экземпляра: для auth и core |
| Flyway | — | Версионные миграции схемы БД |
| Apache Kafka | 7.5 (Confluent) | Асинхронная очередь задач экспорта |
| JWT (jjwt) | 0.12.5 | Stateless аутентификация (access + refresh токены) |
| Apache POI | 5.2.5 | Импорт студентов из Excel-файлов |
| Google Sheets API | v4 | Создание и форматирование таблиц |
| Google Drive API | v3 | Управление правами доступа |
| Google Apps Script API | v1 | Привязка bound-скриптов к таблицам |
| Gradle (Kotlin DSL) | — | Система сборки |

### Frontend

| Технология | Версия | Назначение |
|---|---|---|
| React | 18.2 | UI-библиотека |
| Vite | 5.2 | Сборщик (dev-server + production build) |
| React Router | 6.30 | Клиентский роутинг (SPA) |
| Nginx | Alpine | Веб-сервер + reverse proxy к backend |

### Инфраструктура

| Технология | Назначение |
|---|---|
| Docker | Контейнеризация каждого сервиса |
| Docker Compose | Оркестрация всего окружения (7 контейнеров) |

---

## Архитектура

Проект построен по принципу **Microservices Architecture**. Каждый сервис — независимое Spring Boot приложение со своей базой данных.

### Сервисы

**`auth-service`** — аутентификация и авторизация
- Регистрация и вход по email/пароль (BCrypt + JWT)
- Google OAuth 2.0: хранит `refresh_token` для экспорта
- Межсервисный endpoint `/api/auth/google/token` (защищён `X-Service-Secret`)

**`core-statement-service`** — бизнес-логика
- Управление шаблонами ведомостей с версионированием
- Хранение академических данных: преподаватели, группы, студенты, дисциплины
- Генерация `StatementInstance` из шаблона + студентов
- Компиляция `RenderPlan` и публикация задач в Kafka
- Приём результатов экспорта из Kafka

**`google-export-service`** — рендеринг в Google Sheets
- Консьюмер Kafka: получает `ExportJobRequestedMessage` с `RenderPlan`
- Создаёт / обновляет Google Spreadsheet через Sheets API
- Вшивает `DeveloperMetadata` (ключи `edusheets.*`) в строки и колонки
- Привязывает bounds Apps Script с `onEdit`-охранником
- Читает отредактированные значения обратно (Reverse Sync)

**`frontend`** — React SPA
- Template Builder: визуальный трёхпанельный редактор шаблонов
- Форма генерации ведомости, просмотр, ссылки на Google Таблицы
- CRUD студентов, групп, преподавателей, дисциплин

---

## Быстрый старт

### Требования

- Docker Desktop 24+
- Google Cloud Project с включёнными APIs: Sheets, Drive, Apps Script
- OAuth 2.0 Client ID (Desktop или Web application)

### Запуск

```bash
# 1. Клонировать репозиторий
git clone <repo-url>
cd sheets

# 2. Создать файл окружения
touch .env
# заполнить переменные (см. раздел ниже)

# 3. Поднять всё окружение одной командой
docker compose up --build

# Приложение доступно на http://localhost:3000
```

### Подключение Google аккаунта (для экспорта)

1. Открыть `http://localhost:3000` → войти
2. Перейти в настройки → «Подключить Google аккаунт»
3. Пройти OAuth consent flow — разрешить необходимые scopes
4. После подключения экспорт в Google Таблицы станет доступен

---

## Переменные окружения

Все переменные задаются в файле `.env` в корне проекта.

| Переменная | Назначение |
|---|---|
| `JWT_SECRET` | Секрет для подписи JWT токенов (min 32 символа) |
| `INTERNAL_SERVICE_SECRET` | Секрет для межсервисных запросов |
| `GOOGLE_CLIENT_ID` | OAuth 2.0 Client ID из Google Cloud Console |
| `GOOGLE_CLIENT_SECRET` | OAuth 2.0 Client Secret |
| `GOOGLE_REDIRECT_URI` | Redirect URI (должен совпадать с настройками в Google Cloud) |
| `AUTH_DB_NAME` / `AUTH_DB_USERNAME` / `AUTH_DB_PASSWORD` | Параметры БД auth-сервиса |
| `CORE_DB_NAME` / `CORE_DB_USERNAME` / `CORE_DB_PASSWORD` | Параметры БД core-сервиса |

---

## Ключевые механизмы

### RenderPlan — провайдер-нейтральный контракт

Core-сервис компилирует [`RenderPlan`](backend/core-statement-service/src/main/kotlin/com/example/sheets/core/export/contract/RenderPlan.kt) — полное описание ведомости (листы, строки, ячейки, форматирование, формулы) без какой-либо привязки к Google. [`GoogleRenderMapper`](backend/google-export-service/src/main/kotlin/com/example/sheets/export/domain/mapper/GoogleRenderMapper.kt) переводит это описание в конкретные API-вызовы.

Благодаря этому добавить поддержку Excel-экспорта — значит написать один новый mapper, не трогая бизнес-логику.

### Event-Driven экспорт через Kafka

```
Core  ──▶  statement.export.requested  ──▶  Google Export
Core  ◀──  statement.export.status     ◀──  Google Export
```

Core публикует задачу и не блокируется. Статус (`RUNNING` → `SUCCEEDED` / `FAILED`) обновляется через второй топик.

### DeveloperMetadata — метки на ячейках

В каждую созданную таблицу вшиваются невидимые метаданные API:

| Уровень | Примеры ключей |
|---|---|
| Spreadsheet | `edusheets.statementId`, `edusheets.templateVersionId` |
| Column | `edusheets.bindingId`, `edusheets.editable`, `edusheets.dataType`, `edusheets.options` |
| Row | `edusheets.rowId`, `edusheets.studentId`, `edusheets.attemptIndex` |

Это позволяет [`ReverseSyncAdapter`](backend/google-export-service/src/main/kotlin/com/example/sheets/export/domain/sync/ReverseSyncAdapter.kt) читать оценки обратно в БД без привязки к A1-нотации — данные находятся по `rowId`/`bindingId` даже если учитель отсортировал строки.

### Apps Script — защита ячеек

К каждой таблице программно привязывается [`Code.gs`](backend/google-export-service/src/main/resources/scripts/Code.gs) — bound-скрипт с `onEdit()`-триггером. При каждом редактировании скрипт:

1. Читает `DeveloperMetadata` ячейки
2. Проверяет: разрешено ли редактирование, корректен ли тип данных (число в диапазоне, ENUM-вариант), не превышен ли лимит попыток
3. При нарушении — откатывает изменение через `range.setValue(e.oldValue)`

Это не зависит от `Protected Ranges` и работает даже при copy-paste и CSV-импорте.

### Versioned Templates

Шаблоны ведомостей имеют версии (`DRAFT` → `PUBLISHED`). Генерация возможна только из `PUBLISHED`-версии. В таблице хранится `metamodel_snapshot_json` — полный снимок конфигурации на момент публикации.

### Attempt Log — итерации попыток

Оценочные ячейки поддерживают несколько попыток сдачи (итераций). В Google Таблице это рендерится как collapsible-группа дополнительных колонок. Агрегационная стратегия задаётся в шаблоне: `LAST_FILLED`, `FIRST_FILLED`, `BEST`, `AVG`.

### Системные шаблоны через REST

Системные шаблоны (код с префиксом `SYSTEM_`) — эталонные шаблоны платформы. Они объявляются в [`SystemTemplateCatalog.kt`](backend/core-statement-service/src/main/kotlin/com/example/sheets/core/template/infrastructure/bootstrap/SystemTemplateCatalog.kt) через Kotlin DSL и применяются [`SystemTemplatesSeeder`](backend/core-statement-service/src/main/kotlin/com/example/sheets/core/template/infrastructure/bootstrap/SystemTemplatesSeeder.kt) при каждом старте (pass A — создание, pass B — применение правил).

Тот же механизм доступен через REST без изменения кода и рестарта. Тело запроса — JSON-зеркало Kotlin DSL:

```json
POST /api/admin/system-templates
{
  "code": "SYSTEM_MY_EXAM",
  "title": "Мой экзамен",
  "description": "Описание",
  "sheets": [
    {
      "title": "Ведомость",
      "columns": [
        {
          "key": "student",
          "kind": "SYSTEM",
          "title": "Студент",
          "width": 220,
          "editable": false,
          "sourceRef": "student.name"
        },
        {
          "key": "lab1",
          "kind": "CONTROL",
          "title": "ЛР 1",
          "gradingMethod": "POINTS",
          "config": { "controlType": "LAB", "maxScore": 10.0, "required": true }
        },
        {
          "key": "total",
          "kind": "INDICATOR",
          "title": "Итого баллов",
          "gradingMethod": "POINTS",
          "config": { "indicatorType": "TOTAL_SCORE", "aggregationType": "SUM" },
          "sources": [{ "type": "LOCAL", "key": "lab1" }]
        },
        {
          "key": "finalGrade",
          "kind": "INDICATOR",
          "title": "Итоговая оценка",
          "gradingMethod": "FIVE_POINT",
          "config": {
            "indicatorType": "SEMESTER_GRADE",
            "aggregationType": "SCALE_MAPPING",
            "scaleMapping": [
              { "from": 0,  "to": 59,  "grade": 2 },
              { "from": 60, "to": 74,  "grade": 3 },
              { "from": 75, "to": 89,  "grade": 4 },
              { "from": 90, "to": 100, "grade": 5 }
            ]
          },
          "sourceIndicator": { "type": "LOCAL", "key": "total" }
        },
        {
          "key": "exam",
          "kind": "CONTROL",
          "title": "Экзамен",
          "gradingMethod": "FIVE_POINT",
          "config": { "controlType": "EXAM", "required": true }
        }
      ],
      "groups": [
        { "title": "Работы семестра", "columnKeys": ["lab1"] },
        { "title": "Итоги", "columnKeys": ["total", "finalGrade", "exam"] }
      ]
    }
  ]
}
```

#### Правила описания колонок

| `kind` | Обязательные поля в `config` | Примечание |
|---|---|---|
| `SYSTEM` | — | `sourceRef: "student.name"`, `editable: false` |
| `CONTROL` | `controlType` (LAB, TEST, HOMEWORK, COURSEWORK, ESSAY, PROJECT, EXAM, PASS, SCORE) | `EXAM`/`PASS`/`SCORE` — финальный контроль; допускается только один на шаблон |
| `LESSON` | `lessonType` (LECTURE, LAB, PRACTICE, SEMINAR) | `validationRule` генерируется автоматически |
| `INDICATOR` | `indicatorType`, `aggregationType`, плюс зависимые поля (см. ниже) | Получают `sourceColumnIds` автоматически из `sources` / `sourceIndicator` |
| `EXTRA_FIELD` | — в `config`; нужен `dataType` на верхнем уровне | DATE, STRING, TEXT, INTEGER, DOUBLE, BOOLEAN, ENUM |

#### Сценарии INDICATOR

| `indicatorType` | `aggregationType` | Дополнительно в `config` |
|---|---|---|
| `TOTAL_SCORE` | `SUM`, `WEIGHTED_AVERAGE` | `sources` — список CONTROL-ссылок |
| `AVERAGE_SCORE` | `AVERAGE`, `WEIGHTED_AVERAGE` | `sources` — список CONTROL-ссылок |
| `ADMISSION` | `ALL_REQUIRED_PASSED` | `admissionRule: "ALL_REQUIRED_PASSED"`, `sources` |
| `ADMISSION` | `MIN_ATTENDANCE` | `admissionRule: "MIN_ATTENDANCE"`, `threshold` (число 0–100), `sources` (LESSON), `presentValues` |
| `ADMISSION` | `MIN_COUNT`, `MIN_TOTAL_SCORE` | `admissionRule`, `threshold`, `sources` |
| `SEMESTER_GRADE` | `SCALE_MAPPING` | `sourceIndicator` + `scaleMapping: [{from, to, grade}]` |
| `SEMESTER_GRADE` | `CUSTOM` | `sourceIndicator` + `expression` (IFL) |
| `ATTENDANCE_RATE` | `PERCENTAGE` | `sources` (LESSON), `presentValues: ["Присутствовал"]` |

#### Ссылки на источники (`sources` / `sourceIndicator`)

```json
{ "type": "LOCAL",       "key": "lab1" }
{ "type": "CROSS_SHEET", "key": "lesson1", "sheetTitle": "Посещаемость" }
```

`sources` и `sourceIndicator` нельзя указывать одновременно — используйте одно из двух.

#### Условное форматирование (`conditionalFormattingRules`)

```json
"conditionalFormattingRules": [
  {
    "conditionType": "LESS_THAN",
    "conditionValue": "60",
    "backgroundColor": "#fdeaea",
    "textColor": "#c22929",
    "priority": 1
  },
  {
    "conditionType": "GREATER_OR_EQUAL",
    "conditionValue": "75",
    "backgroundColor": "#d4edda",
    "priority": 2
  }
]
```

`conditionType`: `LESS_THAN`, `LESS_OR_EQUAL`, `GREATER_THAN`, `GREATER_OR_EQUAL`, `EQUAL`, `NOT_EQUAL`, `BETWEEN` (значение `"60,74"`), `IS_EMPTY`, `IS_NOT_EMPTY`, `TEXT_CONTAINS`.

Для `ATTENDANCE_RATE` порог указывается в долях (0.0–1.0): `"conditionValue": "0.75"` соответствует 75%.

---

## API

### auth-service `:8082`

| Метод | Endpoint | Описание |
|---|---|---|
| POST | `/api/auth/register` | Регистрация |
| POST | `/api/auth/login` | Вход, возвращает access + refresh JWT |
| POST | `/api/auth/refresh` | Обмен refresh токена на новую пару |
| GET | `/api/auth/me` | Информация о текущем пользователе |
| GET | `/api/auth/google/url` | URL Google OAuth consent screen |
| GET | `/api/auth/google/callback` | OAuth callback (редирект от Google) |
| GET | `/api/auth/google/status` | Статус подключения Google аккаунта |

### core-statement-service `:8090`

| Метод | Endpoint | Описание |
|---|---|---|
| GET/POST | `/api/templates` | Список и создание шаблонов |
| GET/PUT | `/api/templates/{id}` | Шаблон и его редактирование |
| POST | `/api/templates/{id}/clone` | Создать редактируемую копию (напр. системного) |
| POST | `/api/templates/{id}/versions` | Создание версии |
| POST | `/api/template-versions/{id}/publish` | Публикация версии |
| GET | `/api/template-versions/{id}` | Детальное содержимое версии |
| POST | `/api/template-versions/{id}/validate` | Проверить версию без публикации |
| GET/POST | `/api/statements` | Ведомости |
| POST | `/api/statements/generate` | Генерация ведомости |
| POST | `/api/statements/{id}/export` | Запуск экспорта в Google Sheets |
| GET/POST | `/api/students` | Студенты (+ импорт из Excel) |
| GET/POST | `/api/teachers` | Преподаватели |
| GET/POST | `/api/groups` | Учебные группы |
| GET/POST | `/api/offerings` | Дисциплины/семестры |

**Admin — системные шаблоны** (только для администраторов):

| Метод | Endpoint | Описание |
|---|---|---|
| GET | `/api/admin/system-templates` | Список всех системных шаблонов |
| POST | `/api/admin/system-templates` | Создать системный шаблон из JSON-спека (идемпотентно) |
| POST | `/api/admin/system-templates/{code}/reapply` | Обновить правила/группы без пересоздания версии |
| DELETE | `/api/admin/system-templates/{code}` | Жёстко удалить системный шаблон |

### google-export-service `:8081`

| Метод | Endpoint | Описание |
|---|---|---|
| POST | `/internal/exports/read-values` | Reverse Sync: читает оценки из Google Sheets |
| GET | `/health` | Healthcheck |

---

## Лицензия

Этот проект распространяется по лицензии MIT. Подробности см. в файле LICENSE.
