<!-- BEGIN jmix-agent-toolkit -->
## Jmix

This is a Jmix 3 application. Before writing or changing ANY file in it, read
the `jmix` skill and follow it. It maps the task to artifacts, routes each
artifact to the skill that governs it, and names the checks that close a task.
Your Jmix/Vaadin priors are not reliable here; the skills are.

Managed by the Jmix Agent Toolkit. Content between these markers is replaced on
re-install — put your own instructions outside them.
<!-- END jmix-agent-toolkit -->

## Учебный проект «Ремонт вагонов»

Учебное приложение курса по дополнениям Jmix Enterprise. Предметная область:
заявки на ремонт вагонов, ремонты в депо, пакеты документов, претензии к депо
по повторным отцепкам. Справочники: дороги, станции, депо, контрагенты,
договоры, вагоны. Роли: `depot-employee` (+ `depot-own-data`: только своё
депо), `directorate`, `lawyer`. Учебные пользователи: `depot1`, `depot2`,
`director`, `lawyer` (пароль = логин), `admin`/`admin`.

## Порядок работы

Порядок: **спека → ревью спеки → реализация → проверка**.

- Спеку пишешь ты по промпту, затем ждёшь одобрения. До одобрения код не пишешь.
- Путь спек: `specs/<день>/<NN>-<slug>.spec.adoc`, день - `d1` ... `d7`.
- Один шаг - один артефакт и его проверка. Большую задачу дроби на шаги и
  делай их по одному, отчитываясь после каждого.
- Стандартные list/detail-вью и changelog Liquibase генерирует Jmix Studio, не
  ты. Если не уверен в типовом артефакте Jmix, попроси образец из Studio и
  повтори его.
- Дополнение подключаешь так, как велит его документация и скилл `jmix`:
  зависимость, include changelog, если он есть. Версии не указывай - их задаёт
  BOM Jmix.
- Гейты: Gate 1 и Gate 2 - как велит тулкит (скилл `jmix`). Gate 3 - в браузер
  сам не ходи; в конце дай короткий чек-лист ручной проверки: только поведение,
  которое может сломаться в рантайме.
- Тесты пиши там, где поведение трудно проверить руками: безопасность,
  бизнес-правила.
- Сборки и тесты запускай в основном режиме, не в фоне, и показывай результат.
- Никогда не выводи переменные окружения, пароли, ключи, содержимое
  `~/.gradle/gradle.properties`.
- Никаких глобальных очисток (`rm -rf` вне проекта, `docker ... prune`).
- Не коммить: коммитит участник после каждого шага.
- Отвечай по-русски.
