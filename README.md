# Построитель отчетов из ТМС TestIT

Построитель отчетов на основании ТК из ТМС TestIT генерирует отчеты по входным параметрам 

### Состоит из модулей :
#### Модуль 1. [Метрики АТ/QA](docs/MetricsATQA.md)
#### Модуль 2. [Регрессионная модель (для Тест-анализа)](docs/ProjectTestModel.md)
#### Модуль 3. [Проверка обновления автоматизированной РМ](docs/ATRMUpdate)
#### Модуль 4. [Изменения статусов ТК](docs/RefreshStatusTC.md)
#### Модуль 5. [Обновление РМ АТ в разбиение по периоду](docs/RefreshRMATByPeriod.md)
#### Модуль 6. [Модуль для работы с ALM](docs/NPRIntegration.md)
#### Модуль 7. [TA Release Check gate](docs/ReleaseQAGate.md)
#### [Базовые модули](docs/core.md)

### Конфигурация

#### Для запуска из кода
Заполнить файл [testit.properties](core/src/main/resources/testit.properties) указать
```properties
   url=https://tsit-app1/
   adapterMode=3
   privateToken=<ваш токен>
#доменные пароль и логин необходимы ввиду несовершенства клиентского API 3.x версии TestIT 
   password=<Доменный пароль> 
   username=<Доменный логин>   sectionRegex=.*Регрессионная модель
```

Запуск осуществляется через классы App каждого модуля (public static void main)

#### Для запуска из UI 

В документации соответствующего модуля есть ссылка на инструкцию KMS

### Версии

Актуальная версия MVP

#### Инструментарий АТ

[Инструментарий AT](https://kms.headoffice.psbank.local/content/space/1204/folder/2809)
