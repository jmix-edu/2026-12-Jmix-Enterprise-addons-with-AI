# Ремонт вагонов - учебный проект

Учебное приложение курса «Дополнения Jmix Enterprise, разработка с ИИ-агентом». На нём за
семь дней курса участники вместе с ИИ-агентом добавляют в обычное приложение на Джеймикс
дополнения уровня Enterprise: доски Kanban, карты, группировку с итогами, ограничения
интерфейса по ролям, файлы с версиями по WebDAV, ассистента по данным, бизнес-процессы и
таблицы решений.

Документация Джеймикс на русском: https://docs.jmix.ru/jmix/index.html
(англоязычная - https://docs.jmix.io/jmix/index.html; из РФ она может не открываться,
русская открывается).

## Содержание

- [Предметная область и учётные записи](#предметная-область-и-учётные-записи)
- [Стек и требования](#стек-и-требования)
- [Запуск](#запуск)
- [Типовые проблемы при запуске](#типовые-проблемы-при-запуске)
- [Дополнения в стенде](#дополнения-в-стенде)
- [Настройки по темам](#настройки-по-темам)
- [ИИ в приложении: чат, RAG, ссылки](#ии-в-приложении-чат-rag-ссылки)
- [Карта курса: теги и ветки](#карта-курса-теги-и-ветки)
- [Тесты](#тесты)
- [Агент](#агент)
- [Полезные ссылки](#полезные-ссылки)

## Предметная область и учётные записи

Оператор вагонного парка отдаёт вагоны в ремонт в сторонние депо. Если вагон после ремонта
снова отцепили по той же неисправности раньше гарантийного срока, оператор выставляет депо
претензию. В приложении:

- **Ремонт:** заявки на ремонт (таблица, доска, карта вагонов, ожидающих ремонта), ремонты,
  пакеты документов (таблица и доска).
- **Претензии:** претензии к депо с файлами, письмом-претензией и процессом согласования.
- **Справочники:** вагоны, депо (с картой и зонами обслуживания), порожний пробег, расчёт
  прогона по рельсам, договоры, контрагенты, станции (с картой), железные дороги.
- **ИИ:** помощник по регламентам, база знаний, ассистент по данным («Чаты»); в карточке
  претензии - панель «Спросить ИИ о претензии».
- **Администрирование:** пользователи.

При первом запуске база заполняется учебными данными: 4 дороги, 27 учебных станций, 10 депо,
200 вагонов, ремонты за полгода, повторные отцепки и претензии. Справочник станций сети
(около 2,5 тыс. станций с координатами из OpenStreetMap) загружается из ресурса
`data/network-stations.csv`. Начать с чистыми данными: остановить приложение и удалить папку
`.jmix/hsqldb`.

| Логин | Пароль | Роль | Что видит |
|---|---|---|---|
| admin | admin | Full Access | всё |
| depot1 | depot1 | Сотрудник депо + «Только своё депо» | депо Лихоборы: свои заявки, ремонты, претензии |
| depot2 | depot2 | Сотрудник депо + «Только своё депо» | депо Ярославль |
| director | director | Дирекция | претензии, согласование, карты, отчётность |
| lawyer | lawyer | Юрист | претензии, файлы, письмо-претензия, процесс |

Роли - в коде, пакет `security`: `DepotEmployeeRole`, `DepotOwnDataRole` (ограничение по
строкам), `DirectorateRole`, `LawyerRole`, `FullAccessRole`, `UiMinimalRole`. Пароли учебные,
вход по умолчанию подставляет `admin` (свойства `ui.login.default*`, перед боевым развёртыванием
их убирают).

Статусы пакетов документов меняет заглушка внешней системы раз в минуту
(`wr.packet-simulator.enabled`, по умолчанию включена).

## Стек и требования

| Что | Версия |
|---|---|
| Джеймикс | 3.1.1 (плагин `io.jmix`, `bomVersion = '3.1.1'`) |
| Spring Boot | 4.1 (из BOM Джеймикс) |
| Vaadin | 25.3 (из BOM Джеймикс) |
| Spring AI | 2.0 (из BOM Джеймикс) |
| Java | 21 |
| База | HSQLDB файлом в `.jmix/hsqldb/wr` (`;shutdown=true`), в тестах - в памяти |
| Сборка | Gradle (обёртка `./gradlew` в проекте) |

Что нужно на машине:

1. **JDK 21.**
2. **Доступ к премиум-репозиторию Джеймикс.** Дополнения Enterprise и BPM лежат в
   `https://nexus.jmix.io/repository/premium`, учётные данные берутся из свойств
   `premiumRepoUser` и `premiumRepoPass`. Задайте их в `~/.gradle/gradle.properties` (не в
   проекте, не в git). Как получить доступ и что делать в закрытом контуре:
   https://docs.jmix.ru/jmix/add-ons.html,
   https://docs.jmix.ru/jmix/private-artifact-repository.html,
   https://docs.jmix.ru/jmix/isolated-network.html.
3. **Доступ к npm-реестру.** Первый запуск собирает фронтенд Vaadin и ставит пакеты npm
   (в том числе моделер BPMN). Без доступа к реестру приложение не поднимется.
4. **Ключ модели для ИИ-функций** - переменная окружения `OPENROUTER_API_KEY` (см.
   [AI Tools](#ai-tools-и-модель-через-openrouter)). Без неё приложение запускается, падает
   только первый вопрос ассистенту.
5. По желанию: **LibreOffice 6.3+** для правки файлов по WebDAV, **Python 3** для утилит в
   `tools/`.

## Запуск

Из терминала:

```
./gradlew bootRun
```

Из IntelliJ IDEA с Jmix Studio - конфигурацией запуска приложения (Studio создаёт её сама).

Приложение: http://localhost:8080. Первый запуск долгий (сборка фронтенда, Liquibase создаёт
схему, загрузка учебных данных), следующие - заметно быстрее. Браузер сам не открывается
(`vaadin.launch-browser=false`).

После старта в фоне грузится граф железнодорожных путей (1-2 секунды, в логе «Граф путей
загружен за ... мс»). Пока он грузится, расчёт прогона и порожний пробег показывают прямые
линии и предупреждение.

Запуск с HTTPS (нужен для правки файлов в LibreOffice) - в разделе
[WebDAV, HTTPS и LibreOffice](#webdav-https-и-libreoffice).

## Типовые проблемы при запуске

| Что видно | Причина | Что делать |
|---|---|---|
| `Could not acquire change log lock` | приложение было остановлено аварийно (kill -9, сбой), Liquibase оставил блокировку в файловой HSQLDB | остановить приложение и удалить `.jmix/hsqldb`: база создастся заново с теми же учебными данными |
| «Asset not found» или пустая страница после `./gradlew clean` | устаревший `src/main/bundles/dev.bundle` после очистки сборки | удалить `src/main/bundles/dev.bundle` и папку `build`, запустить снова: бандл пересоберётся |
| В IDEA при запуске `IndexNotReadyException` (часто из шага Liquibase) | запуск, пока IDEA ещё индексирует проект или синхронизирует Gradle (например, сразу после перехода на другой тег) | дождаться конца индексации и запустить снова; если повторяется - убрать шаг Liquibase из «Before launch» (миграции применит само приложение) или запустить `./gradlew bootRun` |
| Ассистент отвечает ошибкой авторизации, хотя ключ в терминале есть | IDEA запущена из ярлыка и не видит переменных из профиля оболочки | добавить `OPENROUTER_API_KEY` в Environment variables конфигурации запуска или запускать IDEA из терминала, где ключ задан |
| Расчёт прогона и порожний пробег рисуют прямые | граф путей ещё грузится или выключен (`wr.rail-graph.enabled=false`) | подождать пару секунд после старта, проверить свойство |
| Файл по ссылке не открывается в LibreOffice | нет HTTPS или сертификат не доверенный | см. [WebDAV, HTTPS и LibreOffice](#webdav-https-и-libreoffice) |

Останавливать приложение - своим процессом (по PID или кнопкой Stop в IDE), не
`pkill -f java`: на машине курса обычно запущено несколько приложений.

## Дополнения в стенде

Все из `build.gradle`. Ссылки - на русскую документацию Джеймикс 3.1.

| Дополнение | Артефакт | Зачем в стенде | Где в интерфейсе | Документация |
|---|---|---|---|---|
| Tabbed Application Mode | `io.jmix.tabbedmode` | экраны открываются вкладками в главном окне (день 1) | любой экран из меню | https://docs.jmix.ru/jmix/tabbed-mode/index.html |
| UI Recovery | `io.jmix.uirecovery` | черновики карточки претензии: несохранённое не теряется (день 1) | карточка претензии | https://docs.jmix.ru/jmix/ui-recovery/index.html |
| Kanban | `io.jmix.kanban` | доска заявок на ремонт с переходами статуса, доска пакетов документов (день 2) | Ремонт → Доска заявок, Доска пакетов | https://docs.jmix.ru/jmix/kanban/index.html |
| Group Data Grid | `io.jmix.groupgrid` | ремонты, сгруппированные по депо и виду, с итогами; претензии по контрагенту и этапу (день 2) | Ремонт → Ремонты; Претензии | https://docs.jmix.ru/jmix/groupdatagrid/index.html |
| Grid Export | `io.jmix.gridexport` | выгрузка списка претензий в Excel | Претензии → кнопка выгрузки над таблицей | https://docs.jmix.ru/jmix/grid-export/index.html |
| Maps | `io.jmix.maps` | карта депо с числом ремонтов и зонами обслуживания, вагоны, ожидающие ремонта, станции, порожний пробег, расчёт прогона (дни 3-4) | Справочники → Карта депо, Станции на карте, Порожний пробег, Расчёт прогона; Ремонт → Вагоны, ожидающие ремонта | https://docs.jmix.ru/jmix/maps/index.html |
| UI Constraints | `io.jmix.uiconstraints` | карточка претензии по ролям: что видит и правит депо, юрист, дирекция (день 4) | карточка претензии | https://docs.jmix.ru/jmix/uiconstraints/index.html |
| WebDAV | `io.jmix.webdav` (+ `-rest`, `-flowui`) | файлы претензии с версиями, правка в LibreOffice, письмо-претензия документом WebDAV (день 5) | карточка претензии, блок «Файлы» | https://docs.jmix.ru/jmix/webdav/index.html |
| Reports | `io.jmix.reports` | письмо-претензия из шаблона DOCX (день 5) | карточка претензии → «Сформировать письмо» | https://docs.jmix.ru/jmix/reports/index.html |
| AI Tools | `io.jmix.aitools` (+ `-flowui`, `-flowui-data`) | ассистент по данным приложения для дирекции и юриста (день 5) | ИИ → Чаты | https://docs.jmix.ru/jmix/ai-tools/index.html |
| AI Chat | `io.jmix.aichat:jmix-aichat-flowui-starter` | готовый чат `aiChat` поверх своего провайдера ответа: помощник по регламентам (RAG) и чат в карточке претензии | ИИ → Помощник по регламентам; карточка претензии → «Спросить ИИ о претензии» | https://docs.jmix.ru/jmix/ai-chat/index.html |
| BPM | `io.jmix.bpm` (+ `-flowui`) | процесс «Претензия депо» с задачами ролям, форма согласования, маршрут согласования по сумме через DMN (дни 6-7) | BPM → Мои задачи, Определения процессов; карточка претензии → запуск процесса | https://docs.jmix.ru/jmix/bpm/index.html |
| Notifications | `io.jmix.notifications` | напоминание дирекции о просроченном согласовании (день 7) | индикатор уведомлений в шапке | https://docs.jmix.ru/jmix/notifications/index.html |
| Data Tools | `io.jmix.datatools` | просмотр любых сущностей администратором (инспектор сущностей) | меню администрирования дополнения | https://docs.jmix.ru/jmix/data-tools/index.html |
| Локализация RU | `io.jmix.translations:jmix-translations-ru` | русский интерфейс фреймворка и дополнений, единственная локаль `ru` | весь интерфейс | https://docs.jmix.ru/jmix/localization/index.html |

Хранилище файлов - локальное (`io.jmix.localfs`):
https://docs.jmix.ru/jmix/files/file-storage.html.

BPM - отдельная подписка уровнем выше Enterprise. Enterprise-дополнения и BPM работают с
ключом подписки курса.

Как устанавливать дополнения (зависимость плюс подключение changelog дополнения, если оно
приносит таблицы): https://docs.jmix.ru/jmix/add-ons.html. Через Studio (Marketplace)
changelog подключается сам; при ручной правке `build.gradle` его include в
`src/main/resources/com/company/wagonrepair/liquibase/changelog.xml` добавляют руками.

## Настройки по темам

Основной файл - `src/main/resources/application.properties`. Свои свойства стенда - с
префиксом `wr.`.

| Свойство | По умолчанию | Что делает |
|---|---|---|
| `wr.demo-data.enabled` | `true` | учебные данные при первом старте |
| `wr.station-directory.import-enabled` | `true` | загрузка справочника станций сети из ресурса |
| `wr.packet-simulator.enabled` | `true` | заглушка внешней системы меняет статусы пакетов раз в минуту |
| `wr.map.tile-url` | пусто | подложка карт: пусто - OpenStreetMap, иначе шаблон своего сервера тайлов с `{z}/{x}/{y}` |
| `wr.rail-graph.enabled` | `true` | граф путей OSM грузится в фоне; `false` - пути по прямой |
| `wr.claim.approval-timeout` | `P3D` в коде, на стенде `PT1M` | срок согласования претензии (ISO 8601), после него дирекции уходит напоминание |

### AI Tools и модель через OpenRouter

Ассистент по данным (день 5) ходит к модели через OpenAI-совместимый API OpenRouter:

```properties
spring.ai.openai.base-url=https://openrouter.ai/api/v1
spring.ai.openai.api-key=${OPENROUTER_API_KEY}
spring.ai.openai.chat.options.model=z-ai/glm-5.2
spring.ai.openai.chat.options.reasoning-effort=low
# Персональные данные пользователей внешней модели не отдаём
jmix.aitools.dataload.exclude-entities=wr_User
```

- Ключ - **только из окружения**, в файлы проекта его не пишут.
- Ассистент видит данные с правами текущего пользователя: `DataManager` применяет права на
  сущности и ограничения по строкам. Права на чтение отдельных атрибутов на скалярных полях
  при загрузке данных не проверяются - то, что не должно уходить во внешнюю модель, закрывают
  исключением сущностей или атрибутов в настройках AI Tools.
- Другую модель задают одной строкой `spring.ai.openai.chat.options.model`; другой
  OpenAI-совместимый сервер (в том числе свой, в закрытом контуре) - `base-url` и ключом.

Документация: https://docs.jmix.ru/jmix/ai-tools/getting-started.html,
свойства - https://docs.jmix.ru/jmix/ai-tools/properties.html,
инструменты ассистента - https://docs.jmix.ru/jmix/ai-tools/tools.html.

### WebDAV, HTTPS и LibreOffice

Файлы претензии хранятся документами WebDAV с версиями. По ссылке в карточке документ
открывается в настольном редакторе, сохранение даёт новую версию. Редактор подключается к
приложению по базовой авторизации (логин и пароль приложения), поэтому **нужен HTTPS**:
офисные приложения не пускают базовую авторизацию по HTTP. Без HTTPS работает всё, кроме
правки в редакторе.

Свойства WebDAV в `application.properties` стенда не записаны, их передают при запуске
(файл свойств ниже):

- `jmix.webdav.url-prefix` - адрес для ссылок, по умолчанию `https://localhost:8443/webdav`;
- `jmix.webdav.applications` - каким приложением открывать какие расширения. Для LibreOffice -
  как в примере ниже, по умолчанию там Microsoft Office.

Документация: https://docs.jmix.ru/jmix/webdav/index.html,
HTTPS и настольные приложения - https://docs.jmix.ru/jmix/webdav/configuring-https.html,
свойства - https://docs.jmix.ru/jmix/webdav/webdav-properties.html.

**Сертификат.** Самоподписанный сертификат `localhost` (keytool) не годится: проверено на
курсе, ему не верят ни Chrome, ни LibreOffice. Нужен свой корневой сертификат и подписанный им
сертификат `localhost` - так делает mkcert из документации. Хватает `openssl`:

```bash
openssl req -x509 -new -nodes -newkey rsa:2048 -sha256 -days 365 \
  -keyout ca.key -out ca.crt -subj "/CN=Wagon Repair training local CA" \
  -addext "basicConstraints=critical,CA:TRUE" -addext "keyUsage=critical,keyCertSign,cRLSign"
openssl req -new -nodes -newkey rsa:2048 -keyout localhost.key -out localhost.csr -subj "/CN=localhost"
printf "basicConstraints=CA:FALSE\nkeyUsage=critical,digitalSignature,keyEncipherment\nextendedKeyUsage=serverAuth\nsubjectAltName=DNS:localhost,IP:127.0.0.1,IP:::1\n" > leaf.ext
openssl x509 -req -in localhost.csr -CA ca.crt -CAkey ca.key -CAcreateserial \
  -out localhost.crt -days 365 -sha256 -extfile leaf.ext
openssl pkcs12 -export -name localhost -inkey localhost.key -in localhost.crt \
  -certfile ca.crt -out keystore.p12
```

Ключи и хранилище держите вне проекта и вне git.

**Доверие корню.** Корень нужен в двух местах, после этого браузер и LibreOffice
перезапустить целиком:

```bash
# LibreOffice из пакетов Linux проверяет сертификат по системному списку корней
# (системные curl и OpenSSL), база Firefox ему не нужна
sudo cp ca.crt /usr/local/share/ca-certificates/wagon-repair-training-ca.crt
sudo update-ca-certificates
# Chrome на Linux - база NSS пользователя (certutil из пакета libnss3-tools)
certutil -A -d sql:$HOME/.pki/nssdb -n "Wagon Repair training local CA" -t "C,," -i ca.crt
# Firefox - то же в папку профиля или «Настройки → Сертификаты → Импортировать»
```

Если корня нет в системном списке, LibreOffice молча рвёт соединение (в протоколе TLS -
«unknown ca»), а пользователь видит «не открывает».

**Запуск с HTTPS.** Файл свойств рядом с проектом, например `https.properties`:

```properties
server.port=8443
server.ssl.enabled=true
server.ssl.key-store-type=PKCS12
server.ssl.key-store=file:/путь/к/keystore.p12
server.ssl.key-alias=localhost
jmix.webdav.url-prefix=https://localhost:8443/webdav
jmix.webdav.applications={"vnd.libreoffice.command":{"name":"LibreOffice","protocols":{"writable":"vnd.libreoffice.command:ofe|u|","read_only":"vnd.libreoffice.command:ofv|u|"},"extensions":["odt","ods","odp","doc","docx","xls","xlsx","ppt","pptx"]}}
```

Пароль хранилища - переменной окружения, не в файле:

```bash
SERVER_SSL_KEY_STORE_PASSWORD=... \
SPRING_CONFIG_ADDITIONAL_LOCATION=file:https.properties \
./gradlew bootRun
```

Из IDE - те же две переменные в окружении конфигурации запуска, вместе с
`OPENROUTER_API_KEY`. Приложение: https://localhost:8443. Щелчок по ссылке на файл в карточке
претензии открывает LibreOffice, он спрашивает логин и пароль приложения.

**Права на файлы.** Протокол WebDAV проверяет права на сущности WebDAV, но ограничения по
строкам с претензии и её файлов до документов не доходят. Поэтому роли депо прав на сущности
WebDAV не получают и видят в карточке имя файла без ссылки (проверено на курсе, день 5).

### Граф путей OSM: расчёт прогона и порожний пробег

Экраны «Расчёт прогона» и «Порожний пробег» ищут путь между станциями по графу
железнодорожных путей из OpenStreetMap, а не по прямой. Граф лежит в ресурсах
(`src/main/resources/com/company/wagonrepair/data/rail-graph.bin.gz`, около 7 МБ, около 537
тыс. узлов), грузится в фоне после старта.

- Поиск пути - за интерфейсом `RailRouter`. Своя реализация (сервис маршрутизации
  заказчика, платный API) подменяет стендовую бином `@Primary`; так сделано в тестах
  (`FakeRailRouterConfiguration`).
- Станция привязывается к ближайшему узлу основного пути в пределах 5 км. Дальше - «станция
  далеко от путей», линия рисуется по прямой пунктиром.
- Километры пути - по рельсам с поправкой: подъездные и парковые пути дороже, чтобы путь не
  срезал через них.

Граф собирается офлайн утилитой `tools/rail-graph/build_rail_graph.py` (Python 3 и
`osmium`), источник - выгрузки geofabrik трёх федеральных округов (около 2,3 ГБ):

```bash
python3 -m venv venv && venv/bin/pip install osmium
venv/bin/python -I tools/rail-graph/build_rail_graph.py \
    --out src/main/resources/com/company/wagonrepair/data/rail-graph.bin.gz
```

Выгрузки качаются кусками в несколько потоков (`--threads`, по умолчанию 16) и кэшируются в
`tools/rail-graph/cache` (в git не попадает). Публичные серверы Overpass на декабрь 2026 данные
скриптам не отдают, поэтому geofabrik. Данные OpenStreetMap - под лицензией ODbL, на картах
указывается «© OpenStreetMap contributors».

Справочник станций сети собирается утилитой `tools/network-stations/build_network_stations.py`
(список станций с кодами ЕСР плюс координаты из OSM по тегу `esr:user`).

### Карты

Подложка - OpenStreetMap, свой сервер тайлов - свойством `wr.map.tile-url`. Геометрии
сущностей - типы `io.jmix.maps` (точки депо и станций, полигоны зон обслуживания).
Документация: https://docs.jmix.ru/jmix/maps/index.html.

### UI Constraints

Что видит и правит каждая роль в карточке претензии, задано политиками на компоненты
интерфейса в ресурсных ролях (`@UiComponentPolicy`), отдельного changelog не нужно. Политика
прячет компонент, а не данные: данные закрывают права на сущности и атрибуты.

Политики кэшируются в сессии пользователя. В тестах кэш выключен
(`jmix.uiconstraints.effective-policies-cache-enabled=false`), иначе второй пользователь в
тесте получает политики первого.

Документация: https://docs.jmix.ru/jmix/uiconstraints/index.html.

### BPM и DMN

- Процесс: `src/main/resources/processes/tech-claim.bpmn20.xml` («Претензия депо»: юрист
  готовит, дирекция согласует или возвращает, юрист фиксирует ответ контрагента).
- Таблица решений: `src/main/resources/dmn/claim-approval-route.dmn` (маршрут согласования по
  сумме претензии).
- Процесс запускается из карточки претензии, задачи - в «BPM → Мои задачи», схема - в «BPM →
  Определения процессов» (моделер).
- Первый запуск с BPM пересобирает фронтенд (моделер bpmn-js из npm) и идёт дольше.

Документация: https://docs.jmix.ru/jmix/bpm/index.html,
начало работы - https://docs.jmix.ru/jmix/bpm/getting-started.html.

### Dynamic Model и AI Builder (в стенде не подключены)

На курсе показывались отдельно (день 5, блок 5.4): добавить сущность «Ответ контрагента» без
кода, по запросу словами. Studio при добавлении Dynamic Model ставит только основу, режима AI в
настройках не будет. Полный набор, проверенный на Джеймикс 3.1.1:

```groovy
implementation 'io.jmix.dynmodel:jmix-dynmodel-starter'
implementation 'io.jmix.dynmodel:jmix-dynmodel-flowui-starter'
implementation 'io.jmix.dynmodel:jmix-dynmodel-ai-starter'
implementation 'io.jmix.dynmodel:jmix-dynmodel-ai-flowui-starter'
implementation 'io.jmix.aichat:jmix-aichat-flowui-starter'
implementation 'com.embabel.agent:embabel-agent-openai:1.5.1'
implementation 'com.embabel.agent:embabel-agent-api:1.5.1'
implementation 'com.embabel.agent:embabel-agent-ai:1.5.1'
implementation 'com.embabel.agent:embabel-agent-openai-custom-autoconfigure:1.5.1'
```

```properties
embabel.models.default-llm=${spring.ai.openai.chat.options.model}
embabel.agent.platform.models.openai.custom.base-url=https://openrouter.ai/api/v1
embabel.agent.platform.models.openai.custom.api-key=${OPENROUTER_API_KEY}
embabel.agent.platform.models.openai.custom.models=${spring.ai.openai.chat.options.model}
```

- Без `jmix-aichat-flowui-starter` режим AI падает с «Непредвиденная ошибка»
  (`Unknown component: aiChat`).
- Без настроек Embabel для своей модели мастер пишет «Подготовка модели остановлена».
- Адрес OpenRouter именно с `/v1`, без него 404.
- При ручной правке `build.gradle` в `changelog.xml` добавить include
  `/io/jmix/dynmodel/liquibase/changelog.xml` и `/io/jmix/dynmodelai/liquibase/changelog.xml`.
- Экран - «Настройки динамической модели» (маршрут `dynmod-settings`), режимы «Визуальный»,
  «Код» (YAML), «AI». Права на новую сущность мастер не назначает: их дают ресурсной ролью.

Документация: https://docs.jmix.ru/jmix/dyn-model/index.html.

## ИИ в приложении: чат, RAG, ссылки

Пример сверх программы курса, ветка `final`. Три точки, где ИИ встроен в работу юриста и
дирекции, у всех ответы со ссылками на записи и статьи:

| Где | Что делает | Чем сделано |
|---|---|---|
| ИИ → Помощник по регламентам | вопросы по базе знаний: сроки этапов, гарантия, документы, расчёт суммы | компонент `aiChat` (AI Chat) + свой провайдер ответа с RAG |
| Карточка претензии → «Спросить ИИ о претензии» | то же, но модель видит данные этой претензии и сегодняшнюю дату: «успеваем ли по сроку этапа», «что приложить» | тот же `aiChat` в раскрывающейся панели, кнопки-подсказки через `chat.prompt(...)` |
| ИИ → Чаты (AI Tools) | ассистент по данным находит претензии и заглядывает в регламенты | инструменты `findClaimsWithDueStage` (номера претензий - ссылками) и `searchKnowledgeBase` |

Доступ: дирекция, юрист, администратор (роли `DirectorateRole`, `LawyerRole`, метод
`knowledge()`). Депо ИИ не получает: ни меню, ни панели в карточке, экраны отвечают «Доступ
запрещён». База знаний - сущность `wr_KnowledgeArticle` («ИИ → База знаний»): текст в
Markdown, правится в `markdownEditor` с предпросмотром, дирекция правит, юрист читает. При
первом запуске загружаются 8 учебных статей из `src/main/resources/com/company/wagonrepair/knowledge/`
(регламент выдуман для курса).

### Как устроен RAG (базово)

```
вопрос ─► KnowledgeIndex.search ─► до 4 фрагментов статей ─┐
данные претензии (ClaimContextBuilder) ─────────────────────┼─► промпт ─► модель (поток)
словарь «номер → адрес» (EntityLinks) ──────────────────────┘                 │
                          ссылки на номера в потоке (StreamingLinkifier) ◄─────┘
                          + «Источники:» со ссылками на статьи (кодом, не моделью)
```

- **Фрагменты.** `TextChunker` режет статью по абзацам до 700 символов, каждый фрагмент
  начинается с заголовка своего раздела: без него фрагмент «пять рабочих дней» не находится по
  вопросу о согласовании.
- **Индекс.** `KnowledgeIndex` - `SimpleVectorStore` Spring AI в памяти, перестраивается
  целиком в фоне при старте и после сохранения статьи (запросы склеиваются, `CoalescingRunner`).
  31 фрагмент - около 12 секунд. Для своей базы с тысячами документов - векторная БД (pgvector
  и др.), см. https://docs.spring.io/spring-ai/reference/api/vectordbs.html.
- **Эмбеддинги.** Через тот же OpenRouter и ключ, модель `baai/bge-m3` (многоязычная).
  Модели эмбеддингов OpenAI и Google из РФ OpenRouter не отдаёт (403 «violation of provider
  Terms Of Service»); работают `baai/bge-m3`, `intfloat/multilingual-e5-large`,
  `cohere/embed-multilingual-v3.0`, `qwen/qwen3-embedding-8b`.
- **Отбор.** Порог близости 0,45 и отсечение всего, что отстаёт от лучшего фрагмента больше
  чем на 0,08. Замер на учебных статьях: нужная статья 0,6-0,8, соседние на ту же тему
  0,45-0,56, вопрос о погоде 0,37. Абсолютный порог соседей не отсекает, отставание - отсекает.
- **Без эмбеддингов.** Если модель эмбеддингов недоступна (нет ключа, отказ поставщика) или
  `wr.knowledge.embeddings.enabled=false`, индекс ищет по словам. Ассистент находит хуже, но
  работает; в тестах так и есть.
- **Промпт.** Собирается из сообщений (`SystemMessage`, история, `UserMessage`), а не строкой-
  шаблоном: в текстах статей могут быть фигурные скобки. Компонент `aiChat` передаёт
  провайдеру только текущее сообщение, историю (6 последних пар) держит `RagChatProvider`.

### Ссылки в ответах

Ссылки не зависят от того, вспомнит ли о них модель:

- **Номера записей.** `ПР-0005`, `Р-00104` в тексте ответа превращаются в ссылки на карточки
  (`/techClaims/{id}`, `/repairs/{id}`) прямо в потоке: `StreamingLinkifier` придерживает хвост
  после последнего пробела, номер, разорванный между кусками ответа («П» + «Р-0005»), всё равно
  становится ссылкой, готовая ссылка модели не оборачивается второй раз.
- **Только своё.** Словарь «номер → адрес» собирается через `DataManager` под текущим
  пользователем, поэтому действуют ограничения по строкам: номер чужой или выдуманной записи
  остаётся текстом.
- **Источники.** Под ответом кодом дописывается «Источники:» со ссылками на статьи; если ничего
  не нашлось, ответ так и говорит.
- **Переход.** Щелчок по ссылке открывает карточку или статью новой вкладкой (Tabbed Mode).

### Что уходит во внешнюю модель

- Фрагменты статей базы знаний.
- Данные претензии в панели карточки - `ClaimContextBuilder` проверяет каждый атрибут через
  `EntityAttributeContext`: загрузка через `DataManager` проверяет права на запись, но не на
  отдельные атрибуты, а что пользователю не показывают на экране, не должно уйти и в модель.
- Адреса карточек в модель не передаются: ссылки ставит код по ходу ответа.

### Настройки

```properties
spring.ai.openai.embedding.options.model=baai/bge-m3
wr.knowledge.embeddings.enabled=true      # false - поиск по словам, без запросов к модели
wr.knowledge.chunk-size=700
wr.knowledge.min-score=0.45
wr.knowledge.relative-margin=0.08
wr.knowledge.seed-enabled=true            # учебные статьи при пустой базе знаний
```

Модель чата - та же, что у ассистента AI Tools (`spring.ai.openai.chat.options.model`), ответ
приходит за 4-12 секунд.

### Код

| Класс | Назначение |
|---|---|
| `ai/rag/KnowledgeIndex`, `TextChunker`, `CoalescingRunner` | индекс, фрагменты, склейка перестроений |
| `ai/rag/RagAnswerService` | поиск, промпт, поток ответа, ссылки, источники |
| `ai/rag/RagChatProvider` | `LLMProvider` для `aiChat`, история диалога |
| `ai/rag/ClaimContextBuilder` | данные претензии для промпта по правам на атрибуты |
| `ai/links/Linkifier`, `StreamingLinkifier`, `EntityLinks` | ссылки на записи |
| `ai/KnowledgeSearchTool` | инструмент AI Tools «поиск по базе знаний» |
| `ai/AiConfiguration` | бин индекса из свойств |
| `service/KnowledgeBaseService` | учебные статьи, перестроение индекса |
| `view/knowledge/*` | помощник, список и карточка статей |

Тесты: `ai/links/LinkifierTest`, `ai/rag/*Test` (без Spring, модель и эмбеддинги -
заглушки), `ai/AiKnowledgeIntegrationTest` (база знаний, ссылки по правам, доступ к экранам).

Документация: AI Chat https://docs.jmix.ru/jmix/ai-chat/index.html (компонент
https://docs.jmix.ru/jmix/ai-chat/aiChat.html), инструменты AI Tools
https://docs.jmix.ru/jmix/ai-tools/tools.html, программный API
https://docs.jmix.ru/jmix/ai-tools/programmatic-api.html, `markdownEditor`
https://docs.jmix.ru/jmix/flow-ui/vc/components/markdownEditor.html.

## Карта курса: теги и ветки

Состояние проекта на конец каждого шага курса - git-теги. Догнать группу:

```
git stash
git checkout -b my-dN-MM dN-MM
```

(переход на тег через свою ветку, чтобы не работать в detached HEAD; на курсе - через окна
IDEA).

| Тег | Что добавлено |
|---|---|
| `start` | исходное приложение: сущности, экраны, роли, учебные данные, правила агента |
| `d1-01` | проверка дат ремонта (Bean Validation) |
| `d1-02` | режим вкладок (Tabbed Application Mode) |
| `d1-03` | черновики карточки претензии (UI Recovery) |
| `d2-01` | доска заявок Kanban |
| `d2-02` | допустимые переходы статуса заявки на доске |
| `d2-03` | обзорная доска пакетов документов, только просмотр |
| `d2-04` | группировка ремонтов по депо и виду с итогами |
| `d2-05` | доски и группировка после дня 2: дорожки по депо, метки и цвет карточек |
| `d3-01` | карта депо с числом ремонтов |
| `d3-02` | вагоны, ожидающие ремонта: таблица, фильтр и карта |
| `d4-01` | зоны обслуживания на карте депо |
| `d4-02` | порожний пробег на дату |
| `d4-03` | карточка претензии по ролям (UI Constraints) |
| `d5-01` | файлы претензии с версиями (WebDAV) |
| `d5-02` | ассистент по данным для дирекции и юриста (AI Tools) |
| `d5-03` | письмо-претензия из отчёта в WebDAV |
| `d6-01` | процесс претензии: этапы, исполнители, запуск из карточки, диаграмма (BPM) |
| `d6-02` | форма согласования претензии для дирекции |
| `d7-01` | напоминание дирекции о просроченном согласовании (Notifications) |
| `d7-02` | маршрут согласования по сумме через DMN |

Спеки каждого шага - в папке `specs/` (по дням).

**Ветка `final`** = `d7-02` плюс все примеры ведущего, показанные сверх плана:

- доска заявок: смена депо переносом между дорожками;
- карта депо: перенаправление заявки перетаскиванием в зону другого депо;
- станции сети: справочник из открытых данных, кластеры и тепловые карты;
- один справочник станций, режимы карты заявок, фильтр по дороге;
- зона обслуживания вручную: правка вершин на карте, хранимый полигон, право у дирекции;
- граф путей OSM: расчёт прогона между станциями и порожний пробег по рельсам.

## Тесты

```
./gradlew test
```

- Профиль тестов - `src/test/resources/application-test.properties`: база HSQLDB в памяти,
  выключены заглушка пакетов (`wr.packet-simulator.enabled=false`), загрузка справочника
  станций (`wr.station-directory.import-enabled=false`) и граф путей
  (`wr.rail-graph.enabled=false`), выключен кэш политик UI Constraints. Модель в тестах не
  вызывается, ключ в профиле - заглушка.
- Тесты экранов - через `TabbedModeTestAssistConfiguration` (артефакт
  `jmix-tabbedmode-test-assist`).
- Каждый тест с `@SpringBootTest` поднимает приложение целиком вместе с BPM. Spring
  переиспользует контекст только для одинакового набора классов в `@SpringBootTest(classes =
  ...)`, поэтому новые тесты заводят с тем же набором, что и соседние: каждый новый набор - ещё
  один контекст в памяти, при нескольких лишних полный прогон падает с OutOfMemoryError.
- Поиск пути в тестах - через подменный `FakeRailRouterConfiguration` (без графа).

Документация по тестам в Джеймикс: https://docs.jmix.ru/jmix/testing/index.html.

## Агент

- Правила агента - `AGENTS.md` (в том числе: без `clean` и `--no-daemon`, чужие процессы не
  останавливать).
- Скиллы Джеймикс - `.agents/skills` (Jmix Agent Toolkit, ветка v3).
- На курсе агент - KodaCode CLI в терминале IDE, MCP-сервер документации `jmix-docs`
  (`koda mcp list` показывает его как `Connected`).

Настройка проекта для агента: https://docs.jmix.ru/jmix/agent-setup.html.

## Полезные ссылки

- Документация Джеймикс 3.1: https://docs.jmix.ru/jmix/index.html
- Дополнения и их установка: https://docs.jmix.ru/jmix/add-ons.html
- Премиум-репозиторий и закрытый контур:
  https://docs.jmix.ru/jmix/private-artifact-repository.html,
  https://docs.jmix.ru/jmix/isolated-network.html
- Модель данных: https://docs.jmix.ru/jmix/data-model/index.html
- Интерфейс (Flow UI): https://docs.jmix.ru/jmix/flow-ui/index.html
- Безопасность и роли: https://docs.jmix.ru/jmix/security/index.html
- Локализация: https://docs.jmix.ru/jmix/localization/index.html
- ИИ в Джеймикс (обзор): https://docs.jmix.ru/jmix/concepts/ai.html
- AI Tools: https://docs.jmix.ru/jmix/ai-tools/index.html
- AI Chat: https://docs.jmix.ru/jmix/ai-chat/index.html
- Разработка с ИИ-агентами, Jmix Agent Toolkit: https://docs.jmix.ru/jmix/agent-setup.html
- MCP-сервер документации Джеймикс: https://github.com/jmix-framework/jmix-docs-mcp
- Исходники документации (adoc, удобно читать из РФ):
  https://github.com/jmix-framework/jmix-docs, ветка `release_3_ru`
